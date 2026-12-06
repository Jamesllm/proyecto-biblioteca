# Imagen de la API para Render (u otro servicio que ejecute contenedores).
# Etapa 1: compila el JAR con el JDK 21 y el Maven Wrapper del proyecto.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B -DskipTests package

# Etapa 2: solo el JRE y el JAR, imagen más liviana.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
# Render indica el puerto en la variable PORT; application.properties la lee (server.port=${PORT:8080}).
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
