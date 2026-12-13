FROM eclipse-temurin:25-jre-alpine

WORKDIR /app
COPY ./target/chronos-historical-data-service-*.jar app.jar
CMD ["java", "-jar", "app.jar"]