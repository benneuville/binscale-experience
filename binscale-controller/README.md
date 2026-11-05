# Controller

The `binscale-controller` project is a Java-based application designed to manage the scaling of consumer groups
dynamically. It leverages Kafka for message processing and includes configurable parameters for workload balancing and
scaling strategies.

## Features

- **Dynamic Scaling**: Supports upscaling and downscaling of consumer groups based on workload.
- **Environment Configuration**: Easily configurable via environment variables.
- **Kafka Integration**: Manages consumer groups and partitions for efficient message processing.

## Requirements

- **Java**: Version 11
- **Maven**: For dependency management and build

## Installation

1. Build `binscale-common`
    ```sh
    cd ./binscale-common
    mvn clean install
    ```
2. Build `binscale-controller`
    ```sh
    cd ./binscale-controller
    mvn clean compile
    ```

## Usage

Deployed on a Kubernetes cluster.  
Refer to the [deployment GitHub repository](https://github.com/benneuville/binscale-deployment).

Deployment file template related to the
controller [here](https://github.com/benneuville/binscale-deployment/blob/master/experience/templates/controller.yaml.j2).

## Software Architecture

In it running sequence, the controller is 3 phases built : data collection, decision taking and scaling application.

*[Outdated version (data collection), sequentially valid]*
![controller_sequence_diagram.png](assets%2Fcontroller_sequence_diagram.png)\
*Running sequence loop*

## Environment Variables

*This part is auto generated.*

| Name | Description | Default value |
|-----|--------------|-------------------|
| `DI` | DI value in milliseconds for the controller loop sleep time | *(undefined)* |
| `NUMBER_PARTITIONS` | Number of partitions for the topic | *(undefined)* |
| `REB_TIME` | REB_TIME value in seconds for the rebalancing time | *(undefined)* |
| `FUP` | FUP value for the upscaling threshold | *(undefined)* |
| `FDOWN` | FDOWN value for the downscaling threshold | *(undefined)* |
| `BOOTSTRAP_SERVERS` | Bootstrap servers. Example : 'localhost:9092' | *(undefined)* |
| `CONTROLLER_CONFIG_PATH` | Path to config file | "/config/controller-config.yaml" |
| `REQUEST_TIME_RANGE` | Range time in seconds for the metrics calculation | 2 |
| `REQUEST_TIME_UNIT` | Range time in seconds for the metrics calculation | "s" |
| `SCALING_STRATEGY` | Scaling strategy selector between : 'naive' | ScalingStrategyMapping.BINPACK_NAIVE, ScalingStrategyMapping::getByName |
| `NAMESPACE` | Namespace of the Kubernetes cluster | "default" |
| `WAITING_INTERVAL` | Waiting interval (in ms) before checking consumers readiness after a scaling operation | 250L |
| `TIME_TO_START_CONSUMER` | Waiting interval (in seconds) before starting the consumer after a scaling operation | 1.0 |
| `WSLA_MODE` |  | WslaModeMapper.LOCAL, WslaModeMapper::getByName |

