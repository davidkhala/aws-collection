import assert from 'node:assert/strict';
import {SQS} from '../../sqs.js';
import {LocalStackController} from '../../test-utils/localstack.js';

describe('sqs (local)', function () {
	this.timeout(300000);
	const localstack = new LocalStackController();
	const name = `local-test-${Date.now()}`;
	let sqs;

	before(async () => {
		await localstack.start();
		sqs = new SQS();
	});
	after(async () => {
		await sqs.disconnect();
		await localstack.stop();
	});

	it('standard queue: create, send, receive, delete, destroy', async () => {
		const QueueUrl = await sqs.createSync(name);
		assert.equal(await sqs.getQueueUrl(name), QueueUrl);
		assert.ok((await sqs.list(name)).includes(QueueUrl));

		sqs.as(QueueUrl);
		await sqs.send('hello');
		const [message] = await sqs.receive({timeout: 5000});
		assert.equal(message.Body, 'hello');

		await sqs.delete(message.ReceiptHandle);
		assert.equal(await sqs.receive(), undefined);

		await sqs.destroySync();
		assert.ok(!(await sqs.list(name))?.includes(QueueUrl));
	});

	it('standard queue: queue-level delay', async () => {
		const QueueUrl = await sqs.createSync(`${name}-delay`, false, 30);
		sqs.as(QueueUrl);
		const {Attributes} = await sqs.get();
		assert.equal(Attributes.DelaySeconds, '30');
		await sqs.destroySync();
	});

	it('fifo queue: create, send, receive, destroy', async () => {
		const QueueUrl = await sqs.createSync(name, true);
		assert.ok(QueueUrl.endsWith(`${name}.fifo`));

		sqs.as(QueueUrl);
		await sqs.send('ordered');
		const [message] = await sqs.receive({timeout: 5000});
		assert.equal(message.Body, 'ordered');
		await assert.rejects(sqs.send('later', {timeout: 1000}), /FIFO/);

		await sqs.destroySync();
	});
});
