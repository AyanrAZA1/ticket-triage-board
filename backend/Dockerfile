# Stage 1: build the jar with the full JDK.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Dependencies first: this layer is reused until pom.xml changes.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN sh mvnw -B dependency:go-offline

# Tests run in CI, not here, to keep the image build short.
COPY src/ src/
RUN sh mvnw -B package -DskipTests

# Stage 2: only the Java runtime and the jar.
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as a normal user, not root. It owns /app because the default H2 file goes to /app/data.
RUN useradd --system --no-create-home ticketboard && chown ticketboard /app
COPY --from=build /app/target/ticketboard-*.jar app.jar
USER ticketboard

EXPOSE 8085
ENTRYPOINT ["java", "-jar", "app.jar"]
