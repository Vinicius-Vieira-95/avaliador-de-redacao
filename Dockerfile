# Imagem única: o Spring Boot serve a API (/api) e também o front Angular já compilado.

# 1) Front-end Angular
FROM node:24-slim AS frontend
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2) Back-end Spring Boot, com o front dentro do .jar
FROM eclipse-temurin:25-jdk AS backend
WORKDIR /app
COPY backend/gradlew backend/settings.gradle.kts backend/build.gradle.kts ./
COPY backend/gradle ./gradle
# Baixa o Gradle e as dependências numa camada própria, reaproveitada enquanto o build.gradle.kts não mudar.
RUN sh ./gradlew --no-daemon dependencies > /dev/null
COPY backend/src ./src
COPY --from=frontend /app/dist/frontend/browser ./src/main/resources/static
RUN sh ./gradlew --no-daemon bootJar

# 3) Imagem final, só com o Java de execução e o .jar
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 1001 app
COPY --from=backend /app/build/libs/app.jar app.jar
USER app
# Ajustes para instâncias pequenas (ex.: plano gratuito do Render): menos memória e partida mais rápida.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k"
EXPOSE 10000
ENTRYPOINT ["java", "-jar", "app.jar"]
