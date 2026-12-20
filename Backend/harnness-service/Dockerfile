FROM eclipse-temurin:17-jdk

RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl git libatomic1 python3 python3-pip \
    && curl -fsSL https://deb.nodesource.com/setup_20.x | bash - \
    && apt-get install -y --no-install-recommends nodejs \
    && pip3 install --break-system-packages --no-cache-dir -r https://raw.githubusercontent.com/searxng/searxng/master/requirements.txt setuptools wheel \
    && pip3 install --break-system-packages --no-cache-dir --no-build-isolation git+https://github.com/searxng/searxng.git \
    && pip3 install --break-system-packages --no-cache-dir crawl4ai \
    && python3 -m playwright install --with-deps chromium \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /workspace

COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -q -DskipTests dependency:go-offline

COPY src ./src

EXPOSE 8080

CMD ["./mvnw", "spring-boot:run"]
