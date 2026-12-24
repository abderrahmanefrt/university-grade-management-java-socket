FROM eclipse-temurin:21-jdk

WORKDIR /app
COPY . .

RUN mkdir -p build \
    && javac --release 21 -encoding UTF-8 -d build -sourcepath src src/fr/campus/Demarrer.java

ENV CAMPUS_HTTP_HOST=0.0.0.0
EXPOSE 8080

CMD ["sh", "-c", "CAMPUS_HTTP_PORT=${PORT:-8080} exec java -cp build fr.campus.Demarrer tout"]
