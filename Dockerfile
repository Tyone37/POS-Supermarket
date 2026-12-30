FROM node:22-bookworm-slim AS frontend
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --include=dev

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY --from=frontend /usr/local/bin/node /usr/local/bin/node
COPY --from=frontend /app/node_modules ./node_modules
COPY pom.xml tsconfig.json ./
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-noble
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends mysql-server-core-8.0 mysql-client-core-8.0 \
    && rm -rf /var/lib/apt/lists/* && useradd --create-home demo
WORKDIR /app
COPY --from=build /app/target/pos-supermarket-*.jar app.jar
COPY database/schema.sql database/seed.sql database/dev-sample-data.sql demo-accounts.sql start-demo.sh ./
USER demo
EXPOSE 10000
CMD ["sh", "start-demo.sh"]
