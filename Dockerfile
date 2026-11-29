# syntax=docker/dockerfile:1
# Образ микросервиса. Модуль Maven выбирается аргументом сборки:
#   docker build --build-arg MODULE=order-service -t gruzline/order-service:1.0.0 .

# ---------- этап 1: сборка исполняемого JAR ----------
FROM eclipse-temurin:21-jdk AS build
ARG MODULE
WORKDIR /src
COPY . .
# кэш локального репозитория Maven сохраняется между сборками образов
RUN --mount=type=cache,target=/root/.m2 \
    chmod +x mvnw && ./mvnw -B -q -pl ${MODULE} -am package -DskipTests
# распаковка JAR по слоям: зависимости меняются реже кода приложения
RUN cp ${MODULE}/target/${MODULE}-1.0.0.jar /application.jar && cd / && \
    java -Djarmode=tools -jar application.jar extract --layers --destination /layers

# ---------- этап 2: среда выполнения ----------
FROM eclipse-temurin:21-jre
RUN useradd --create-home --uid 10001 app
WORKDIR /app
COPY --from=build /layers/dependencies/ ./
COPY --from=build /layers/spring-boot-loader/ ./
COPY --from=build /layers/snapshot-dependencies/ ./
COPY --from=build /layers/application/ ./
USER app
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -Dfile.encoding=UTF-8"
ENTRYPOINT ["java", "-jar", "application.jar"]
