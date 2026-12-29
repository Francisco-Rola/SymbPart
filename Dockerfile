FROM maven:3.9-eclipse-temurin-21
RUN apt-get update && apt-get install -y --no-install-recommends make libgmp-dev libmetis5 \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /work
COPY pom.xml Makefile ./
COPY resources/ resources/
COPY src/ src/
COPY tests/ tests/
COPY profiles/ profiles/
RUN mvn -B test
CMD ["make", "demo"]
