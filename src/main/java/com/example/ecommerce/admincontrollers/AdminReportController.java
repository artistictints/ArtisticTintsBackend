package com.example.ecommerce.admincontrollers;

import com.example.ecommerce.adminservices.AdminReportService;
import com.example.ecommerce.dto.BusinessReportResponse;
import java.time.LocalDate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/reports")
public class AdminReportController {
    private final AdminReportService adminReportService;

    public AdminReportController(AdminReportService adminReportService) {
        this.adminReportService = adminReportService;
    }

    @GetMapping("/daily")
    public BusinessReportResponse daily(@RequestParam LocalDate date) {
        return adminReportService.daily(date);
    }

    @GetMapping("/monthly")
    public BusinessReportResponse monthly(@RequestParam String month,
                                          @RequestParam(required = false) Integer year) {
        return adminReportService.monthly(month, year);
    }

    @GetMapping("/yearly")
    public BusinessReportResponse yearly(@RequestParam int year) {
        return adminReportService.yearly(year);
    }

    @GetMapping("/overall")
    public BusinessReportResponse overall() {
        return adminReportService.overall();
    }
}
