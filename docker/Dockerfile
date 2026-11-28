# Stage 1: Build the application with Maven and JDK 25
FROM maven:3.9-eclipse-temurin-25 AS build-booking

WORKDIR /workspace

COPY cottage-booking/pom.xml ./
COPY cottage-booking/src ./src

RUN mvn -B -ntp clean package

# Stage 2: Build Cottage Booking SSWAP application
FROM maven:3.9-eclipse-temurin-25 AS build-sswap

WORKDIR /workspace

COPY cottage-booking-sswap/pom.xml ./
COPY cottage-booking-sswap/src ./src

RUN mvn -B -ntp clean package

# Stage 3: Run the WAR on Tomcat 11
FROM tomcat:11.0-jdk25-temurin

# Deploy Cottage Booking
COPY --from=build-booking \
    /workspace/target/cottage-booking.war \
    /usr/local/tomcat/webapps/cottage-booking.war

# Deploy Cottage Booking SSWAP
COPY --from=build-sswap \
    /workspace/target/cottage-booking-sswap.war \
    /usr/local/tomcat/webapps/cottage-booking-sswap.war

EXPOSE 8080

CMD ["catalina.sh", "run"]
