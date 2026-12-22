# syntax=docker/dockerfile:1

FROM maven:3.10.3-eclipse-temurin-25 AS build
WORKDIR /build
COPY . .
RUN mvn -B -ntp -pl listo-schema liquibase:help
ENTRYPOINT ["sh", "-c", "mvn -B -ntp -o liquibase:update -pl listo-schema \
            -Dliquibase.url=${LIQUIBASE_URL:-jdbc:postgresql://postgres:5432/app} \
            -Dliquibase.username=${LIQUIBASE_USERNAME:-app}"]
