// DynamoManager.localhost() targets amazon/dynamodb-local (docker compose up -d dynamodb-local). Real credentials are never forwarded.
process.env.accessKeyId = 'test';
process.env.secretAccessKey = 'test';
process.env.region = 'us-east-1';
