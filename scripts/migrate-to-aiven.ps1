param(
    [Parameter(Mandatory = $true)][string]$DbHost,
    [Parameter(Mandatory = $true)][int]$DbPort,
    [Parameter(Mandatory = $true)][string]$DbName,
    [Parameter(Mandatory = $true)][string]$DbUser,
    [string]$DbPassword,
    [string]$CaCert,
    [string]$LocalDb = 'ecommerce_db',
    [string]$LocalUser = 'root',
    [string]$LocalPassword,
    [switch]$SkipData,
    [string]$DumpPath = (Join-Path $env:TEMP 'ecommerce_db_aiven_dump.sql')
)

$ErrorActionPreference = 'Continue'

function Fail([string]$Message) {
    Write-Host "ERROR: $Message" -ForegroundColor Red
    exit 1
}

function Quote-Arg([string]$Value) {
    if ($null -eq $Value) { return '""' }
    if ($Value -match '[\s"]') { return '"' + ($Value -replace '"', '\"') + '"' }
    return $Value
}

function Invoke-Mysql([string]$MysqlExe, [string[]]$Arguments, [string]$Password) {
    $previous = $env:MYSQL_PWD
    $env:MYSQL_PWD = $Password
    try {
        $output = & $MysqlExe @Arguments 2>&1 |
            Where-Object { $_ -is [string] -and $_ -notmatch '^mysql: \[Warning\]' }
        $code = $LASTEXITCODE
        return [pscustomobject]@{ Code = $code; Output = (($output | ForEach-Object { "$_" }) -join "`n").Trim() }
    }
    finally {
        if ($null -eq $previous) { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
        else { $env:MYSQL_PWD = $previous }
    }
}

function Read-RequiredPassword([string]$Prompt) {
    $secure = Read-Host -AsSecureString $Prompt
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

$mysql = (Get-Command mysql.exe -ErrorAction SilentlyContinue).Source
if (-not $mysql -and (Test-Path 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe')) {
    $mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
}
if (-not $mysql) { Fail 'mysql.exe was not found. Install the MySQL client or add it to PATH.' }

$mysqldump = (Get-Command mysqldump.exe -ErrorAction SilentlyContinue).Source
if (-not $mysqldump -and (Test-Path 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe')) {
    $mysqldump = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysqldump.exe'
}
if (-not $mysqldump) { Fail 'mysqldump.exe was not found. Install the MySQL client tools or add them to PATH.' }

if (-not $DbPassword) { $DbPassword = Read-RequiredPassword "Password for $DbUser@$DbHost" }
if (-not $LocalPassword) { $LocalPassword = Read-RequiredPassword "Password for local $LocalUser@127.0.0.1" }

$sslArgs = @('--ssl-mode=REQUIRED')
if ($CaCert) {
    if (-not (Test-Path -LiteralPath $CaCert)) { Fail "CA certificate not found: $CaCert" }
    $sslArgs = @('--ssl-mode=VERIFY_IDENTITY', "--ssl-ca=$CaCert")
}

$cloudArgs = @(
    "--host=$DbHost",
    "--port=$DbPort",
    "--user=$DbUser",
    "--connect-timeout=20"
) + $sslArgs

$localArgs = @(
    '--host=127.0.0.1',
    '--port=3306',
    "--user=$LocalUser",
    '--ssl-mode=DISABLED'
)

Write-Host "==> Testing local MySQL ($LocalDb)" -ForegroundColor Cyan
$localTest = Invoke-Mysql $mysql ($localArgs + @('-N', '-B', '-e', 'SELECT VERSION();')) $LocalPassword
if ($localTest.Code -ne 0) { Fail "Local MySQL connection failed: $($localTest.Output)" }
Write-Host "    local: $($localTest.Output)"

Write-Host "==> Testing Aiven MySQL ($DbHost`:$DbPort)" -ForegroundColor Cyan
$cloudTest = Invoke-Mysql $mysql ($cloudArgs + @('-N', '-B', '-e', 'SELECT VERSION(), CURRENT_USER();')) $DbPassword
if ($cloudTest.Code -ne 0) { Fail "Aiven MySQL connection failed: $($cloudTest.Output)" }
Write-Host "    cloud: $($cloudTest.Output)"
if ($cloudTest.Output -match 'MariaDB') {
    Write-Host '    note: server reports MariaDB-compatible version.' -ForegroundColor Yellow
}

if (-not $SkipData) {
    $createSql = 'CREATE DATABASE IF NOT EXISTS `' + $DbName + '` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;'
    Write-Host "==> Ensuring cloud database $DbName exists" -ForegroundColor Cyan
    $create = Invoke-Mysql $mysql ($cloudArgs + @('-e', $createSql)) $DbPassword
    if ($create.Code -ne 0) { Fail "Could not create database ${DbName}: $($create.Output)" }

    Write-Host "==> Dumping local database $LocalDb" -ForegroundColor Cyan
    $dumpArgs = @(
        '--host=127.0.0.1',
        '--port=3306',
        "--user=$LocalUser",
        '--ssl-mode=DISABLED',
        '--single-transaction',
        '--quick',
        '--routines',
        '--triggers',
        '--set-gtid-purged=OFF',
        '--no-tablespaces',
        '--column-statistics=0',
        '--default-character-set=utf8mb4',
        $LocalDb
    )

    $previous = $env:MYSQL_PWD
    $env:MYSQL_PWD = $LocalPassword
    try {
        $quoted = ($dumpArgs | ForEach-Object { Quote-Arg $_ }) -join ' '
        $dumpErr = Join-Path $env:TEMP 'ecommerce_db_aiven_dump.err'
        $proc = Start-Process -FilePath $mysqldump -ArgumentList $quoted `
            -RedirectStandardOutput $DumpPath -RedirectStandardError $dumpErr `
            -NoNewWindow -PassThru -Wait
        if ($proc.ExitCode -ne 0) {
            $err = Get-Content $dumpErr -Raw -ErrorAction SilentlyContinue
            Fail "mysqldump failed with exit code $($proc.ExitCode): $err"
        }
    }
    finally {
        if ($null -eq $previous) { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
        else { $env:MYSQL_PWD = $previous }
    }
    $size = (Get-Item -LiteralPath $DumpPath).Length
    Write-Host "    dump written: $DumpPath ($size bytes)"
    if ($size -le 0) { Fail 'The generated dump is empty.' }

    Write-Host "==> Importing into Aiven database $DbName" -ForegroundColor Cyan
    $importArgs = @(
        "--host=$DbHost",
        "--port=$DbPort",
        "--user=$DbUser",
        '--connect-timeout=20',
        '--default-character-set=utf8mb4'
    ) + $sslArgs + @($DbName)
    $importErr = Join-Path $env:TEMP 'ecommerce_db_aiven_import.err'
    $importOut = Join-Path $env:TEMP 'ecommerce_db_aiven_import.out'

    $previous = $env:MYSQL_PWD
    $env:MYSQL_PWD = $DbPassword
    try {
        $quoted = ($importArgs | ForEach-Object { Quote-Arg $_ }) -join ' '
        $proc = Start-Process -FilePath $mysql -ArgumentList $quoted `
            -RedirectStandardInput $DumpPath -RedirectStandardOutput $importOut `
            -RedirectStandardError $importErr -NoNewWindow -PassThru -Wait
        if ($proc.ExitCode -ne 0) {
            $err = Get-Content $importErr -Raw -ErrorAction SilentlyContinue
            Fail "mysql import failed with exit code $($proc.ExitCode): $err"
        }
    }
    finally {
        if ($null -eq $previous) { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
        else { $env:MYSQL_PWD = $previous }
    }
}
else {
    Write-Host "==> SkipData set: creating schema only" -ForegroundColor Cyan
    $dumpArgs = @(
        '--host=127.0.0.1',
        '--port=3306',
        "--user=$LocalUser",
        '--ssl-mode=DISABLED',
        '--single-transaction',
        '--no-data',
        '--routines',
        '--triggers',
        '--set-gtid-purged=OFF',
        '--no-tablespaces',
        '--column-statistics=0',
        '--default-character-set=utf8mb4',
        $LocalDb
    )
    $previous = $env:MYSQL_PWD
    $env:MYSQL_PWD = $LocalPassword
    try {
        $quoted = ($dumpArgs | ForEach-Object { Quote-Arg $_ }) -join ' '
        $proc = Start-Process -FilePath $mysqldump -ArgumentList $quoted `
            -RedirectStandardOutput $DumpPath -NoNewWindow -PassThru -Wait
        if ($proc.ExitCode -ne 0) { Fail "mysqldump failed with exit code $($proc.ExitCode)" }
    }
    finally {
        if ($null -eq $previous) { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
        else { $env:MYSQL_PWD = $previous }
    }

    $createSql = 'CREATE DATABASE IF NOT EXISTS `' + $DbName + '` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;'
    $create = Invoke-Mysql $mysql ($cloudArgs + @('-e', $createSql)) $DbPassword
    if ($create.Code -ne 0) { Fail "Could not create database ${DbName}: $($create.Output)" }

    $importArgs = @(
        "--host=$DbHost",
        "--port=$DbPort",
        "--user=$DbUser",
        '--connect-timeout=20',
        '--default-character-set=utf8mb4'
    ) + $sslArgs + @($DbName)
    $importErr = Join-Path $env:TEMP 'ecommerce_db_aiven_import.err'
    $previous = $env:MYSQL_PWD
    $env:MYSQL_PWD = $DbPassword
    try {
        $quoted = ($importArgs | ForEach-Object { Quote-Arg $_ }) -join ' '
        $proc = Start-Process -FilePath $mysql -ArgumentList $quoted `
            -RedirectStandardInput $DumpPath -RedirectStandardError $importErr `
            -NoNewWindow -PassThru -Wait
        if ($proc.ExitCode -ne 0) {
            $err = Get-Content $importErr -Raw -ErrorAction SilentlyContinue
            Fail "mysql import failed with exit code $($proc.ExitCode): $err"
        }
    }
    finally {
        if ($null -eq $previous) { Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue }
        else { $env:MYSQL_PWD = $previous }
    }
}

Write-Host '==> Verifying table row counts' -ForegroundColor Cyan
$tablesResult = Invoke-Mysql $mysql ($localArgs + @('-N', '-B', '-e', "SHOW TABLES FROM ``$LocalDb``;")) $LocalPassword
if ($tablesResult.Code -ne 0) { Fail "Could not list local tables: $($tablesResult.Output)" }
$tables = @($tablesResult.Output -split "`n" | ForEach-Object { $_.Trim() } | Where-Object { $_ })
$mismatches = 0
$report = @()
foreach ($table in $tables) {
    $localCount = Invoke-Mysql $mysql ($localArgs + @('-N', '-B', '-e', "SELECT COUNT(*) FROM ``$LocalDb``.``$table``;")) $LocalPassword
    $cloudCount = Invoke-Mysql $mysql ($cloudArgs + @('-N', '-B', '-e', "SELECT COUNT(*) FROM ``$DbName``.``$table``;")) $DbPassword
    $l = if ($localCount.Code -eq 0) { [int]$localCount.Output } else { -1 }
    $c = if ($cloudCount.Code -eq 0) { [int]$cloudCount.Output } else { -1 }
    $ok = ($l -ge 0 -and $l -eq $c)
    if (-not $ok) { $mismatches++ }
    $report += [pscustomobject]@{ Table = $table; Local = $l; Cloud = $c; Match = $ok }
}
$report | Format-Table -AutoSize | Out-String | Write-Host
if ($mismatches -gt 0) {
    Fail "$mismatches table(s) do not match between local and cloud."
}

Write-Host ''
Write-Host 'SUCCESS: local data is now in Aiven.' -ForegroundColor Green
Write-Host 'Start the backend with these environment variables:' -ForegroundColor Green
Write-Host "  `$env:DB_URL='jdbc:mysql://${DbHost}:${DbPort}/${DbName}?sslMode=VERIFY_IDENTITY&useSSL=true'"
Write-Host "  `$env:DB_USERNAME='$DbUser'"
Write-Host "  `$env:DB_PASSWORD='<your Aiven password>'"
Write-Host 'Then restart the backend. For strict certificate verification, pass -CaCert and use a truststore URL.'
