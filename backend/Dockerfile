FROM eclipse-temurin:25-jdk
ARG SPRING_PROFILE
ENV SPRING_PROFILES_ACTIVE=${SPRING_PROFILE}

RUN mkdir -p /var/log/parceo && \
    chmod -R 755 /var/log/parceo

VOLUME /tmp
VOLUME ["/var/log/parceo"]

ARG JAVA_OPTS
ENV JAVA_OPTS=$JAVA_OPTS

COPY target/parceo-1.0.0-SNAPSHOT.jar parceo.jar

EXPOSE 8080

CMD ["java", "-jar", "parceo.jar"]