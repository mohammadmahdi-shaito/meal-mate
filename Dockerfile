FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN --mount=type=cache,id=mealmate-maven,target=/root/.m2/repository mvn -B -ntp package
COPY docker/Health.java .
RUN javac Health.java

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/meal-mate-1.0.0.jar app.jar
COPY --from=build /build/Health.class .
RUN useradd --system --uid 10001 meal
USER 10001
EXPOSE 8080
HEALTHCHECK --interval=20s --timeout=6s --start-period=20s --retries=4 CMD ["java","Health"]
ENTRYPOINT ["java","-jar","/app/app.jar"]
