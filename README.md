# Cottage Booking & SSWAP Service

A Java / Maven application suite containing three web applications that are built as WAR files and deployed together in one Apache Tomcat 11 container:

1. Cottage Booking – the original cottage-search application.
2. Cottage Booking SSWAP – exposes the cottage-search functionality as an SSWAP semantic web service.
3. Cottage Booking Mediator – provides the mediator application for submitting requests to a remote service and viewing its response.

The Docker setup uses a multi-stage Dockerfile. Each Maven project is built independently, the three WAR files are exported to their respective local target/ directories, and the same WAR files are deployed to Tomcat.

## 1. Project Structure

```text
.
├── README.md
├── Dockerfile
├── docker-compose.yml
├── build.sh
│
├── cottage-booking/
│   ├── pom.xml
│   ├── src/
│   └── target/                  # Generated cottage-booking.war
│
├── cottage-booking-sswap/
│   ├── pom.xml
│   ├── src/
│   └── target/                  # Generated cottage-booking-sswap.war
│
└── cottage-booking-mediator/
    ├── pom.xml
    ├── src/
    └── target/                  # Generated cottage-booking-mediator.war
```
The target/ directories are Maven build output directories. They do not need to be committed to Git; Maven/Docker generates the WAR files there.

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
    +----------+------------+-----------------------------+
    |                       |                             |
    |                       |                             |
Cottage Booking        SSWAP Service                    Mediator
    |                       |                             |
cottage-booking.war   cottage-booking-sswap.war  cottage-booking-mediator.war  
    |                       |                             |
    +-----------------------+-----------------------------+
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

## 5. Build and Run the Applications

Open a terminal in the project root directory (`CottageBookingService`).

### Build Docker image and start Tomcat

```bash
./build.sh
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
| Cottage Booking Mediator | http://localhost:8080/cottage-booking-mediator/ |

**Note:** Individual servlet endpoints may require additional paths after these application context paths.


## 9. Important Notes

- Both applications run independently as separate WAR deployments.
- Only one Tomcat 11 instance is running.
- Both applications share port `8080`.
- Tomcat automatically assigns context paths based on WAR filenames.
- Each application is built using its own Maven project and dependencies.
- Rebuilding the Docker image is necessary after changing application source code.

## 10. License

This project was developed for educational and academic purposes as part of the Semantic Technologies coursework.