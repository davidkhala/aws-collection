import {createServer} from 'node:net';
import {LocalstackContainer} from '@testcontainers/localstack';
import {Controller} from '@davidkhala/light/vendor/testcontainers.js';

const PORT = 4566;

/**
 * Throw-away LocalStack container. `start()` also points the AWS SDK at it (AWS_ENDPOINT_URL);
 * real credentials are never forwarded. LocalStack itself needs LOCALSTACK_AUTH_TOKEN.
 */
export class LocalStackController extends Controller {
	get port() {
		return this.handler.getMappedPort(PORT);
	}

	async start() {
		// LocalStack embeds its own host:port in URLs it returns (e.g. SQS QueueUrl), so the host port must be known up front.
		const port = await new Promise(resolve => {
			const server = createServer().listen(0, '127.0.0.1', () => {
				const {port} = server.address();
				server.close(() => resolve(port));
			});
		});
		this.container = new LocalstackContainer('localstack/localstack:latest')
			.withExposedPorts({container: PORT, host: port})
			.withEnvironment({
				LOCALSTACK_AUTH_TOKEN: process.env.LOCALSTACK_AUTH_TOKEN ?? '',
				LOCALSTACK_HOST: `localhost.localstack.cloud:${port}`
			});
		await super.start();
		// an IP endpoint makes the S3 client use path-style addressing
		process.env.AWS_ENDPOINT_URL = `http://127.0.0.1:${this.port}`;
		process.env.accessKeyId = 'test';
		process.env.secretAccessKey = 'test';
		process.env.region = 'us-east-1';
	}
}
