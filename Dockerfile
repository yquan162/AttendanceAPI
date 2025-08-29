FROM gradle:7.4.2-jdk17-amazoncorretto

# DISABLE GRADLE DAEMON from the start
ENV GRADLE_OPTS="-Dorg.gradle.daemon=false"

RUN echo "Starting Spring Boot application setup..."
WORKDIR /app

COPY gradlew .
COPY gradle gradle/
COPY build.gradle .
COPY settings.gradle .

# Fix line endings and set executable
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew

# Copy source code
COPY src src/

# Verify no daemon is running (optional check)
RUN ./gradlew --version --no-daemon

EXPOSE 8080

# Run without daemon
CMD ["./gradlew", "bootRun", "--no-daemon", "--console=plain"]