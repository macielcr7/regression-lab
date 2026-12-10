FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src/main src/main
RUN --mount=type=cache,target=/root/.m2 sh ./mvnw -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S regressionlab && adduser -S -G regressionlab regressionlab
COPY --from=build /src/target/regression-lab-0.1.0.jar app.jar
USER regressionlab
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
