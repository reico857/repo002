FROM maven:3.9.9-eclipse-temurin-8 AS build

WORKDIR /app
COPY pom.xml ./
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:8-jre

WORKDIR /app
COPY --from=build /app/target/library-management-system.jar ./app.jar
CMD ["java", "-jar", "app.jar", "--verify"]
