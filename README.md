# Cottage Booking & SSWAP Service

A combined deployment of two Java web applications using **Docker, Docker Compose, Apache Tomcat 11, and Java 25**.

The project consists of two independent Maven applications deployed on a single Apache Tomcat instance.

## 1. Project Structure

```text
CottageBookingService/
│
├── cottage-booking/
│   ├── pom.xml
│   └── src/
│
├── cottage-booking-sswap/
│   ├── pom.xml
│   └── src/
│
├── docker/
│   ├── Dockerfile
│   └── docker-compose.yaml
│
├── .gitignore
└── README.md
```

## 2. Technologies

| Technology | Version |
|---|---|
| Java | 25 |
| Apache Maven | 3.9 |
| Apache Tomcat | 11 |
| Jakarta Servlet | 6.0 |
| Docker | Latest |
| Docker Compose | Latest |
| Apache Jena | As specified in `pom.xml` |

## 3. Docker Architecture

Both applications are built independently using Maven and deployed into the same Tomcat container.

```text
                  Docker Compose
                        |
                        |
                Cottage Booking
                   Container
                        |
                 Apache Tomcat 11
                     Port 8080
                        |
             +----------+----------+
             |                     |
             |                     |
       Cottage Booking        SSWAP Service
             |                     |
      cottage-booking.war   cottage-booking-sswap.war
             |                     |
             +----------+----------+
                        |
                 Host Port 8080
```

## 4. Prerequisites

Install the following software:

- Docker Desktop
- Docker Compose

Verify the installations:

```bash
docker --version
docker compose version
```

Java and Maven do not need to be installed locally because the Dockerfile uses Maven and JDK 25 to build both applications.

## 5. Docker Configuration

### Dockerfile

The Dockerfile builds both Maven projects independently and deploys their WAR files into one Tomcat 11 container.

```dockerfile
# Stage 1: Build Cottage Booking application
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


# Stage 3: Deploy both applications on Tomcat 11
FROM tomcat:11.0-jdk25-temurin

COPY --from=build-booking \
    /workspace/target/cottage-booking.war \
    /usr/local/tomcat/webapps/cottage-booking.war

COPY --from=build-sswap \
    /workspace/target/cottage-booking-sswap.war \
    /usr/local/tomcat/webapps/cottage-booking-sswap.war

EXPOSE 8080

CMD ["catalina.sh", "run"]
```

### docker-compose.yaml

```yaml
services:
  cottage-booking:
    build:
      context: ..
      dockerfile: docker/Dockerfile

    container_name: cottage-booking

    ports:
      - "8080:8080"

    restart: unless-stopped
```

## 6. Build and Run the Applications

Open a terminal in the project root directory (`CottageBookingService`).

### Build Docker image and start Tomcat

```bash
docker compose -f docker/docker-compose.yaml up --build -d
```

This command:

1. Builds the Cottage Booking Maven application.
2. Builds the SSWAP Cottage Booking Maven application.
3. Creates a combined Docker image.
4. Deploys both WAR files into Tomcat 11.
5. Starts the Tomcat container.
6. Maps container port `8080` to host port `8080`.

### Check running containers

```bash
docker ps
```

### View Tomcat logs

```bash
docker logs -f cottage-booking
```

Wait until Tomcat reports that the applications have been deployed successfully.

## 7. Access the Applications

Both applications are accessible through the same port, using different context paths.

| Application | URL |
|---|---|
| Cottage Booking | http://localhost:8080/cottage-booking/ |
| Cottage Booking SSWAP | http://localhost:8080/cottage-booking-sswap/ |

**Note:** Individual servlet endpoints may require additional paths after these application context paths.

## 8. Docker Management Commands

### Stop the applications

```bash
docker compose -f docker/docker-compose.yaml down
```

### Restart the applications

```bash
docker compose -f docker/docker-compose.yaml restart
```

### Rebuild after modifying source code

```bash
docker compose -f docker/docker-compose.yaml up --build -d
```

### View application logs

```bash
docker compose -f docker/docker-compose.yaml logs -f
```

### Stop and remove the container

```bash
docker compose -f docker/docker-compose.yaml down
```

## 9. Important Notes

- Both applications run independently as separate WAR deployments.
- Only one Tomcat 11 instance is running.
- Both applications share port `8080`.
- Tomcat automatically assigns context paths based on WAR filenames.
- Each application is built using its own Maven project and dependencies.
- Rebuilding the Docker image is necessary after changing application source code.

## 10. License

This project was developed for educational and academic purposes as part of the Semantic Technologies coursework.