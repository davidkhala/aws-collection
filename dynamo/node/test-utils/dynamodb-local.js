import {GenericContainer, Wait} from 'testcontainers';
import {Controller} from '@davidkhala/light/vendor/testcontainers.js';

const PORT = 8000;

/**
 * Throw-away official DynamoDB Local container. `start()` also sets dummy credentials for the AWS SDK;
 * real credentials are never forwarded.
 */
export class DynamoDBLocalController extends Controller {
	constructor() {
		super();
		this.container = new GenericContainer('amazon/dynamodb-local:latest')
			.withExposedPorts(PORT)
			.withWaitStrategy(Wait.forHttp('/', PORT).forStatusCodeMatching(status => status < 500));
	}

	get port() {
		return this.handler.getMappedPort(PORT);
	}

	async start() {
		await super.start();
		process.env.accessKeyId = 'test';
		process.env.secretAccessKey = 'test';
		process.env.region = 'us-east-1';
	}
}
