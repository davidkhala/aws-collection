# 
## Run the local tests
`nodejs/format`, `s3/node`, `sqs/node`, `kms/node`, `ec2/node` and `dynamo/node` provide `npm run test:local`, which runs against throw-away containers started by [testcontainers](https://node.testcontainers.org/) instead of a real AWS account. Each module keeps its container controller in `test-utils/`.

| Service | Emulator | Modules |
|---|---|---|
| STS, S3, SQS, KMS, EC2 | LocalStack (requires `LOCALSTACK_AUTH_TOKEN`) | `nodejs/format`, `s3/node`, `sqs/node`, `kms/node`, `ec2/node` |
| DynamoDB | official `amazon/dynamodb-local` | `dynamo/node` |

```bash
export LOCALSTACK_AUTH_TOKEN=...   # https://app.localstack.cloud/workspace/auth-tokens
cd sqs/node && npm install && npm run test:local
```

A Docker-compatible runtime is required. With Podman, point `DOCKER_HOST` at its API socket (`podman machine inspect --format '{{.ConnectionInfo.PodmanSocket.Path}}'`) and set `TESTCONTAINERS_RYUK_DISABLED=true`.

The LocalStack-based tests reach the container through the SDK's `AWS_ENDPOINT_URL` environment variable, and the credentials and region are fixed by the controller. The `local` job in `.github/workflows/node.yaml` runs the same scripts and reads the token from the `LOCALSTACK_AUTH_TOKEN` repository secret.

Services without a free emulator (MSK and X-Ray are only emulated by LocalStack's Ultimate plan) are not covered.
