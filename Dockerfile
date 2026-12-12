# =====================================================================
#  Dockerfile -- builds and runs any one of the six Spring Boot services
# =====================================================================
#  ONE FILE FOR ALL SIX. The service is chosen with a build arg:
#
#      docker build --build-arg SERVICE=auth-service -t auth-service .
#
#  and in render.yaml each service sets `args: {SERVICE: <name>}`.
#
#  Why not one Dockerfile per service? They would be six identical files
#  that drift apart the first time someone edits only one of them.
#
#  ---------------------------------------------------------------------
#  HOW IT WORKS
#  ---------------------------------------------------------------------
#  Stage 1  Maven downloads dependencies and compiles. Layered on
#           pom.xml alone first, so editing a .java file does not
#           re-download the whole dependency tree on every build.
#  Stage 2  A JRE only. The JDK, Maven, the source and the build cache
#           are all left behind, which is most of the image size.
#
#  A container runs as ONE service on ONE port. That is what "six
#  microservices" means in practice -- there is no single image that
#  starts all six, because then they would share a process and lose the
#  separate deployment that the whole arrangement is for.
# =====================================================================

# ---- which service to build; overridden by the caller ----
# NOTE: only ARG may precede the first FROM; ENV/RUN need a build stage
# (BuildKit: "no build stage in current context"), so the fail-fast
# checks live in Stage 1 below instead.
ARG SERVICE


# =====================================================================
#  Stage 1 -- build
# =====================================================================
FROM maven:3.9-eclipse-temurin-21 AS build

ARG SERVICE
ENV SERVICE=${SERVICE}
# ---- fail fast and early on a missing arg ----
RUN test -n "$SERVICE" || (echo "ERROR: build with --build-arg SERVICE=<name>" && exit 1)
WORKDIR /build

# Dependency layer first. This is the single biggest build-time win in a
# Java container: the download is cached until pom.xml itself changes.
COPY ${SERVICE}/pom.xml ./pom.xml
RUN mvn -B -q dependency:go-offline

# Now the source.
COPY ${SERVICE}/src ./src

# -DskipTests because the test run is the CI's job, not the image's. A
# failed build should fail here, before anything is pushed anywhere.
RUN mvn -B -q clean package -DskipTests


# =====================================================================
#  Stage 2 -- run
# =====================================================================
FROM eclipse-temurin:21-jre-jammy AS runtime

ARG SERVICE
ENV SERVICE=${SERVICE}

# A non-root user. A container process that runs as root turns any
# container-escape bug into a host-root bug.
RUN groupadd --system spring && useradd --system --gid spring --create-home spring

# curl for the HEALTHCHECK below. The temurin JRE image ships without it,
# and without this the healthcheck would always fail, so the container would
# be killed and restarted forever while the application itself was fine.
# --no-install-recommends keeps the layer to curl alone rather than the
# documentation every apt package would otherwise pull in.
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /build/target/*.jar /app/app.jar
RUN chown -R spring:spring /app

USER spring:spring

# PORT is set by the platform. 8080 is the conventional default; each
# application.properties reads ${PORT:...} and falls back to its own
# development port when it is unset.
ENV PORT=8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080

# Fails the container if the app is up but not answering, so the platform
# stops routing to it. Spring Boot answers this from the actuator
# dependency added to every service's pom.xml.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD curl -fsS "http://localhost:${PORT}/actuator/health" || exit 1

# exec form: the JVM is PID 1 and receives SIGTERM directly, so a rolling
# deploy actually shuts the service down instead of waiting to be killed.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
