# Estagio de build: compila e empacota o jar com Maven; nada daqui vai para a imagem final.
# 3.9.16 = mesma versao de Maven que o wrapper fixa (maven-wrapper.properties): imagem, local e CI buildam igual.
FROM maven:3.9.16-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# -DskipTests: o build da imagem so empacota o artefato — os testes rodam fora dele (./mvnw test ou verify).
# O cache mount do BuildKit persiste o ~/.m2 entre builds (padrao oficial para gerenciadores de
# pacote): mudou so o codigo, o Maven reaproveita as dependencias baixadas e apenas compila.
# O cache vive no builder, fora da imagem; docker builder prune o esvazia (o build seguinte re-baixa uma vez).
RUN --mount=type=cache,target=/root/.m2 mvn clean package -DskipTests

# Estagio final: apenas o JRE 25, o curl do healthcheck e o jar — sem Maven, JDK ou codigo-fonte.
FROM eclipse-temurin:25-jre
# curl: usado pelo healthcheck do compose (GET /actuator/health/readiness).
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
# Usuario nao-root com UID fixo 10001: o processo Java roda sem privilegios de root.
RUN useradd -u 10001 -m appuser
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
USER 10001
EXPOSE 8080
# Perfil 'container' como default da imagem, via env var — e nao -D/argumento no ENTRYPOINT:
# na precedencia do Spring a env var perde para os dois, entao so assim o SPRING_PROFILES_ACTIVE
# do runtime (docker run -e, compose, k8s) sobrepoe o default de fato.
ENV SPRING_PROFILES_ACTIVE=container
# MaxRAMPercentage=75: o heap usa ate 75% do limite de memoria do container (default do JDK: 25%) —
# o teto real vem do limite que o runtime impoe ao container.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
