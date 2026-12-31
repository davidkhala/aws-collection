// Point the AWS SDK at LocalStack (docker compose up -d localstack). Real credentials are never forwarded.
process.env.AWS_ENDPOINT_URL ??= 'http://127.0.0.1:4566';
process.env.accessKeyId = 'test';
process.env.secretAccessKey = 'test';
process.env.region = 'us-east-1';
