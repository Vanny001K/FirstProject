FROM node:22-alpine AS frontend-build
WORKDIR /frontend
COPY FronEnd/pwa-sales/package*.json ./
RUN npm ci
COPY FronEnd/pwa-sales/ ./
ENV VITE_API_BASE_URL=/api
RUN npm run build

FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app
COPY . .
COPY --from=frontend-build /frontend/dist/ /app/src/main/resources/static/
RUN ./mvnw clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 10000
ENTRYPOINT ["java", "-Duser.timezone=Asia/Phnom_Penh", "-jar", "app.jar"]
