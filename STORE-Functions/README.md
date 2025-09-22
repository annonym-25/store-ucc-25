# STORE Functions

This project contains the implementation of the STORE client,
as well as the testbed and playground functions that demonstrate how to use STORE.

## Client

The client is split into multiple libraries.

The [API](api) contains model and interface definitions. This can be seen as a language agnostic API description.

The [CORE](core) contains a Kotlin implementation of the client. This is specific to Kotlin but not tied to any FAAS
framework.

The [BINDING](binding-quarkus) contains the wiring code to use the library with a FAAS Framework.
In this project the binding for quarkus (Funqy or Rest) is implemented.

## Testbed and Playground

The playground contains a series of functions that interact with STORE in a Kubernetes/Knative environment.

[Gradle Convention Plugins](functions/gradle/build-conventions) are used to encapsulate common logic for all functions.
A finished plugin is the way that STORE can be presented to the end user.

### Simple Interactions

Simple store and retrieve use cases can be found [here](functions/store-function)
and [here](functions/retrieve-function) for files.
Row based store and retrieve can be found [here](functions/store-row-function)
and [here](functions/retrieve-row-function).

Testing the hosted functions (depends on the URL) can be done via:

Store row:

````bash
curl -X POST http://store-row-function.default.<<ip>>.nip.io/store -H "Content-Type: application/json" -d "\"testKey\"" -v
curl -X POST http://store-row-function.default.<<ip>>.nip.io/storeSimple -H "Content-Type: application/json" -d "\"testSimple\"" -v
````

Retrieve row:

````bash
curl -X POST "http://retrieve-row-function.default.<<ip>>.nip.io/retrieve" -H "Content-Type: application/json" -d "\"testKey\"" -v
curl -X POST "http://retrieve-row-function.default.<<ip>>.nip.io/retrieveSimple" -H "Content-Type: application/json" -d "\"testSimple\"" -v
````

Store file:

````bash
curl -X POST http://store-function.default.<<ip>>.nip.io/store      -H "Content-Type: application/json"      -d "\"Hello, this is dummy content from curl\"" -v
````

Retrieve file:

````bash
curl -X GET "http://retrieve-function.default.<<ip>>.nip.io/retrieve" -v
````

Minio migration function:

````bash
curl -X GET "http://minio-migration-function.default.<<ip>>.nip.io/storeAndRetrieve" -v
````

Minio migration function (migrated):

````bash
curl -X GET "http://minio-migrated-function.default.<<ip>>.nip.io/storeAndRetrieve" -v
````

### Workflow Interactions

Workflows can be created by creating a directory in [functions](functions) that starts with `workflow_`.

A simple linear workflow can be found [here](functions/workflow-linear).

To start the workflow an additional function is exposed that sends a cloud-event to a broker.
While this is not strictly necessary, being able to test workflows by sending HTTP requests is very convenient.

Internally Knative eventing (Sequences, Triggers etc) are used to wire the functions together.
It is advised to let functions in workflows consume arbitrary cloud event types and leave the orchestration to higher
level tools.
The default funqy eventing integration is a little silly concerning this.

Testing the hosted workflows (depends on the URL) can be done via:

Simple Sequential workflow:

````bash
curl -X POST http://trigger-workflow.default.<<ip>>.nip.io/triggerWorkflow -H "Content-Type: application/json" -d "\"test\"" -v
````

Counter Quota workflow:

````bash
curl -X POST http://trigger-counter-workflow.default.<<ip>>.nip.io/triggerWorkflow -H "Content-Type: application/json" -d "\"test\"" -v
````

ShoppingCart workflow:

````bash
curl -X POST http://trigger-shoppingcart-workflow.default.<<ip>>.nip.io/triggerWorkflow -H "Content-Type: application/json" -d "{\"userId\": \"2\",\"itemName\": \"banana2\",\"quantity\": 3}" -v
````

Debug single step:

Manually send cloudevent to step 1

````shell
curl -X POST "http://w-01-store-file.default.<<ip>>.nip.io" -H "Content-Type: application/json" -H "ce-Id: 1234" -H "ce-Specversion: 1.0" -H "ce-type: file.upload" -H "ce-source: curl.manual.test" -H "ce-workflow-id: 2b247172-9795-462a-95c3-2bc46a7419ff" -d '"test"' -v
````

Manually test a step during development

````shell
curl -X POST "http://localhost:8080" -H "Content-Type: application/json" -H "ce-Id: 1234" -H "ce-Specversion: 1.0" -H "ce-type: file.upload" -H "ce-source: curl.manual.test" -H "ce-workflow-id: 2b247172-9795-462a-95c3-2bc46a7419ff" -d '"test"' -v
````

## Deploying Functions

**All the functions** can be built and deployed using the following command (it is advised to run clean beforehand for a
fresh build):

````shell
./gradlew functions:buildAndPushImage
````

**Single functions** use the same command but in the specific project (for example store-row-function)

````shell
./gradlew functions:store-row-function:buildAndPushImage
````

### Native Build

Build manually and then create the image

```shell
./gradlew build -Dquarkus.native.enabled=true -Dquarkus.native.container-build=true -Dquarkus.package.jar.enabled=false
./gradlew functions:buildAndPushNative
```