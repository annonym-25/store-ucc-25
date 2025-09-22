# STORE: Self-Provisioning Storage-as-a-Service for Serverless Functions


## Illustrative Scenario
To better understand the challenges associated with serverless BaaS provisioning, we present a shopping cart management use case in the figure below. Our use case involves verifying input data, managing basket content, collecting statistics, and enriching baskets. It quickly becomes clear that external storage is needed for basket contents, current item stock, and product catalog, as well as for storing analytic data and generated documents. Initially, the developer may opt to model all stored data in a relational database. This includes choosing an offering, defining a schema, setting up user management, utilizing a client in the functions, and managing connections to the database. After all this is set up, the developer notices that storing documents, such as generated order previews, in a relational database might not be the optimal design decision, so they choose to switch to using an object store. Now the cycle of provisioning, data migration, and configuration management begins anew.
Similar cases can be made for using a document database for basket data, warehouses for analytics data, and a key-value-store for stock data. For optimal utilization, the developer must master five different storage technologies and also consider the dimensions of availability, scalability, and cost, turning the need for storing data into a complex engineering task.
STORE abstracts this complexity by mapping basket state, stock, documents, and analytics to the most suitable backends and switching transparently as requirements evolve, allowing developers to focus on business logic rather than storage provisioning and migration.

![workflow](workflow.png)

## Components

The implementation of STORE is structured into three main subprojects, each addressing
a different layer of the system. The first is the [STORE-Operator](STORE-Operator), a Kubernetes
operator built with kubebuilder that is responsible for managing the [STORE-Service](STORE-Service)
and manipulating Knative services. The second is the [STORE-Service](STORE-Service), which handles
provisioning, provides the external API, and performs the translation to underlying
storage backends. The third is the [STORE-SDK](STORE-Functions), designed to integrate with Quarkus
Funqy and serve as the primary interface for function developers. As part of the SDK
project, a zero-touch migration library has been implemented for MinIO, enabling seamless
migration of existing applications without requiring code modifications.