# Step 1: Create the SSWAP Cottage Booking Service and publish its RDG

We'll develop this project one step at a time, starting with the remote SSWAP service. We'll implement the Mediator after the remote service is working.

## 1.1 Import the project into IDE

Keep your existing Task 6 project cottage-booking. This will be a second Maven WAR project, named cottage-booking-sswap.

## 1.2 System Architecture

The new project contains:

![System Architecture](src/main/webapp/images/architecture.png)

The project uses Java 25, Jakarta Servlet 6.0, Apache Jena, and Tomcat 11.0.

## 1.3 What the Servlet does
The included RdgServlet.java:
- Reads RDG.ttl using Apache Jena.
- Converts it to RDF/XML.
- Returns it when another service requests /CottageBookingService.

## 1.4 Build and deploy

For this local setup, both the original cottage-booking WAR and the new cottage-booking-sswap WAR should be deployed to the same Tomcat server on port 8080.

```bash
mvn clean package
```

Deploy the generated target/cottage-booking-sswap.war to Apache Tomcat 11.0.

The response body should contain RDF/XML describing the SSWAP Provider, Resource, Graph, Subject, and Object.

This step implements GET only. It does not yet handle RIG POST requests or produce RRG responses.