# Imagen para desplegar el backend (Render, Railway, etc.). La base de datos es Neon: se pasa DATABASE_URL como variable.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
ENV TZ=America/Lima
# Planes gratuitos tienen ~512 MB: la JVM usa como máximo el 75 %
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC"
EXPOSE 10000
CMD ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
