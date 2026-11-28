# ==========================================
# Stage 1: Build Cottage Booking
# ==========================================
FROM maven:3.9-eclipse-temurin-25 AS build-booking

WORKDIR /workspace

COPY cottage-booking/pom.xml ./
COPY cottage-booking/src ./src

RUN mvn -B -ntp clean package


# ==========================================
# Stage 2: Build Cottage Booking SSWAP
# ==========================================
FROM maven:3.9-eclipse-temurin-25 AS build-sswap

WORKDIR /workspace

COPY cottage-booking-sswap/pom.xml ./
COPY cottage-booking-sswap/src ./src

RUN mvn -B -ntp clean package


# ==========================================
# Stage 3: Build Cottage Booking Mediator
# ==========================================
FROM maven:3.9-eclipse-temurin-25 AS build-mediator

WORKDIR /workspace

COPY cottage-booking-mediator/pom.xml ./
COPY cottage-booking-mediator/src ./src

RUN mvn -B -ntp clean package


# ==========================================
# Stage 4: Export WAR files
# ==========================================
FROM scratch AS export-war

COPY --from=build-booking \
    /workspace/target/cottage-booking.war \
    /cottage-booking/target/cottage-booking.war

COPY --from=build-sswap \
    /workspace/target/cottage-booking-sswap.war \
    /cottage-booking-sswap/target/cottage-booking-sswap.war

COPY --from=build-mediator \
    /workspace/target/cottage-booking-mediator.war \
    /cottage-booking-mediator/target/cottage-booking-mediator.war


# ==========================================
# Stage 5: Run all applications on Tomcat 11
# ==========================================
FROM tomcat:11.0-jdk25-temurin

# Deploy Cottage Booking
COPY --from=build-booking \
    /workspace/target/cottage-booking.war \
    /usr/local/tomcat/webapps/cottage-booking.war

# Deploy Cottage Booking SSWAP
COPY --from=build-sswap \
    /workspace/target/cottage-booking-sswap.war \
    /usr/local/tomcat/webapps/cottage-booking-sswap.war

# Deploy Cottage Booking Mediator
COPY --from=build-mediator \
    /workspace/target/cottage-booking-mediator.war \
    /usr/local/tomcat/webapps/cottage-booking-mediator.war

EXPOSE 8080

CMD ["catalina.sh", "run"]
