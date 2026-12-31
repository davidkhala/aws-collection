# 
## Run the local tests
`nodejs/format`, `s3/node`, `sqs/node`, `kms/node`, `ec2/node` and `dynamo/node` provide `npm run test:local`, which runs against emulators defined in the root [docker-compose.yml](../../docker-compose.yml) instead of a real AWS account.

| Service | Emulator | Modules |
|---|---|---|
| STS, S3, SQS, KMS, EC2 | LocalStack (`http://127.0.0.1:4566`, requires `LOCALSTACK_AUTH_TOKEN`) | `nodejs/format`, `s3/node`, `sqs/node`, `kms/node`, `ec2/node` |
| DynamoDB | official `amazon/dynamodb-local` (`http://127.0.0.1:8000`) | `dynamo/node` |

```bash
export LOCALSTACK_AUTH_TOKEN=...   # https://app.localstack.cloud/workspace/auth-tokens
docker compose up -d localstack dynamodb-local
cd sqs/node && npm install && npm run test:local
```

The LocalStack-based tests reach it through the SDK's `AWS_ENDPOINT_URL` environment variable (default `http://127.0.0.1:4566`); the credentials and region are fixed by `test/local/env.js`. The `local` job in `.github/workflows/node.yaml` runs the same scripts and reads the token from the `LOCALSTACK_AUTH_TOKEN` repository secret.

Services without a free emulator (MSK and X-Ray are only emulated by LocalStack's Ultimate plan) are not covered.
