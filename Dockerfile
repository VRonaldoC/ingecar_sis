# Etapa 1: Construcción usando Maven Wrapper y Amazon Corretto 21
FROM maven:3.9.9-amazoncorretto-21 AS build
WORKDIR /app
COPY . .
RUN chmod +x mvnw && ./mvnw clean package -DskipTests

# Etapa 2: Ejecución ligera con Alpine y límite de RAM para Render (512MB)
FROM amazoncorretto:21-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java -Xmx384m -Xms256m -Dserver.port=${PORT:-8080} -jar app.jar"]
