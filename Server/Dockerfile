# Build: docker build -t central-api Server/
FROM swift:6.2-jammy AS build
WORKDIR /build
COPY Package.swift ./
RUN swift package resolve
COPY Sources ./Sources
COPY Tests ./Tests
RUN swift build -c release --static-swift-stdlib --product CentralAPI \
 && mkdir /staging \
 && cp "$(swift build -c release --show-bin-path)/CentralAPI" /staging/

# Small runtime image: the binary links the Swift runtime statically.
FROM ubuntu:jammy
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates tzdata libcurl4 \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --user-group --create-home --home-dir /app vapor
WORKDIR /app
COPY --from=build --chown=vapor:vapor /staging/CentralAPI /app/
COPY --chown=vapor:vapor Public /app/Public
USER vapor
ENV SQLITE_PATH=/tmp/central.sqlite
EXPOSE 8080
ENTRYPOINT ["./CentralAPI"]
CMD ["serve", "--env", "production", "--hostname", "0.0.0.0", "--port", "8080"]
