FROM gradle:7.4.2-jdk17-alpine

# Set working directory
WORKDIR /app

# Copy the Gradle wrapper and source code
COPY . .

#set permission
RUN chmod +x ./gradlew

# Expose the application port
EXPOSE 8080

# Run the application using Gradle
CMD ["./gradlew", "bootRun"]