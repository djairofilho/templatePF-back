FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 bash ./mvnw --batch-mode --no-transfer-progress verify

FROM eclipse-temurin:25-jre-noble
COPY --from=build /build/target/templatepf-back-*.jar /opt/templatepf/app.jar
RUN install -d -m 0755 -o 10001 -g 10001 /var/lib/templatepf
WORKDIR /var/lib/templatepf
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-Xms64m", "-Xmx320m", "-jar", "/opt/templatepf/app.jar"]
