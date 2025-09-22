# store-service

This project uses Quarkus, the Supersonic Subatomic Java Framework.

If you want to learn more about Quarkus, please visit its website: <https://quarkus.io/>.

## How to deploy

````shell
./gradlew buildAndPushImage
````

Or manually

```shell
./gradlew quarkusBuild
docker build -f src/main/docker/Dockerfile.jvm -t store-service:latest .     
docker push store-service:latest
```

Alternatively do a native build

```shell
./gradlew build -Dquarkus.native.enabled=true -Dquarkus.native.container-build=true -Dquarkus.package.jar.enabled=false -Dquarkus.native.additional-build-args=--initialize-at-run-time=com.datastax.oss.driver.internal.core.metadata.MetadataManager
./gradlew buildAndPushNative
```

## Running the application in dev mode

You can run your application in dev mode that enables live coding using:

```shell script
./gradlew quarkusDev
```

> **_NOTE:_**  Quarkus now ships with a Dev UI, which is available in dev mode only at <http://localhost:8080/q/dev/>.

## Packaging and running the application

The application can be packaged using:

```shell script
./gradlew build
```

It produces the `quarkus-run.jar` file in the `build/quarkus-app/` directory.
Be aware that it’s not an _über-jar_ as the dependencies are copied into the `build/quarkus-app/lib/` directory.

The application is now runnable using `java -jar build/quarkus-app/quarkus-run.jar`.

If you want to build an _über-jar_, execute the following command:

```shell script
./gradlew build -Dquarkus.package.jar.type=uber-jar
```

The application, packaged as an _über-jar_, is now runnable using `java -jar build/*-runner.jar`.

## Creating a native executable

You can create a native executable using:

```shell script
./gradlew build -Dquarkus.native.enabled=true
```

Or, if you don't have GraalVM installed, you can run the native executable build in a container using:

```shell script
./gradlew build -Dquarkus.native.enabled=true -Dquarkus.native.container-build=true
```

You can then execute your native executable with: `./build/store-service-1.0.0-SNAPSHOT-runner`

If you want to learn more about building native executables, please consult <https://quarkus.io/guides/gradle-tooling>.

## Related Guides

- REST ([guide](https://quarkus.io/guides/rest)): A Jakarta REST implementation utilizing build time processing and
  Vert.x. This extension is not compatible with the quarkus-resteasy extension, or any of the extensions that depend on
  it.
- REST Jackson ([guide](https://quarkus.io/guides/rest#json-serialisation)): Jackson serialization support for Quarkus
  REST. This extension is not compatible with the quarkus-resteasy extension, or any of the extensions that depend on it
- Kotlin ([guide](https://quarkus.io/guides/kotlin)): Write your services in Kotlin

## Provided Code

### REST

Easily start your REST Web Services

[Related guide section...](https://quarkus.io/guides/getting-started-reactive#reactive-jax-rs-resources)

## Test large binary upload

Create a test file (Git Bash)

````shell
dd if=/dev/urandom of=largefile.bin bs=1M count=100
````

Post it to locally running service

````shell
curl -v -X POST "http://localhost:8080/store/file" \
  -H "Authorization: Bearer test-token" \
  -H "Version: 1" \
  -F "name=testfile" \
  -F "securityLevel=high" \
  -F "customIdentities=abc123" \
  -F "file=@largefile.bin" \
  --limit-rate 100k
````

````shell
curl -v -X POST "http://localhost:8080/store/file" \
  -H "Authorization: Bearer test-token" \
  -H "Version: 1" \
  -H "Content-Type: multipart/form-data" \
  -F "name=testfile" \
  -F "securityLevel=high" \
  -F "customIdentities=abc123" \
  -F "file=@largefile.bin;type=application/octet-stream" \
  --limit-rate 100k
````