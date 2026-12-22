# ---- Build ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests=false

# ---- Run: JRE tối giản, chạy bằng user không có quyền root ----
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S ketoan && adduser -S -G ketoan ketoan
WORKDIR /app
COPY --from=build /src/target/ketoan-backend-*.jar /app/app.jar
USER ketoan
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -Duser.timezone=Asia/Ho_Chi_Minh"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
