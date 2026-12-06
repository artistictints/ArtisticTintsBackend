# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system app && useradd --system --gid app --home-dir /app app
COPY --from=build /workspace/target/ecommerce-0.0.1-SNAPSHOT.jar /app/app.jar
COPY uploads/product-images /app/uploads/product-images
COPY certs /app/certs
RUN mkdir -p /app/uploads/payment-proofs && chown -R app:app /app
USER app
ENV APP_UPLOAD_DIR=/app/uploads/product-images \
    APP_PAYMENT_UPLOAD_DIR=/app/uploads/payment-proofs
EXPOSE 8082
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
