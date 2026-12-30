import assert from 'node:assert/strict';
import {SQS} from '../sqs.js';

describe('SQS delays', () => {
	const sqs = Object.create(SQS.prototype);
	sqs.sendCommand = async opts => opts;

	it('sets the queue delay in seconds for standard and FIFO queues', async () => {
		let request;
		const queue = Object.create(SQS.prototype);
		queue.sendCommand = async opts => {
			request = opts;
			return {};
		};
		for (const fifo of [false, true]) {
			await queue.create('test', fifo, 15);
			assert.equal(request.Attributes.DelaySeconds, '15');
		}
	});

	it('inherits a queue delay unless the sender supplies a timer', async () => {
		sqs.QueueUrl = 'standard';
		assert.ok(!('DelaySeconds' in await sqs.send('default')));
		assert.equal((await sqs.send('immediate', {timeout: 0})).DelaySeconds, 0);
		assert.equal((await sqs.send('later', {timeout: 5000})).DelaySeconds, 5);
	});

	it('does not send a per-message timer to FIFO queues', async () => {
		sqs.QueueUrl = 'test.fifo';
		const request = await sqs.send('ordered');
		assert.ok(!('DelaySeconds' in request));
		assert.equal(request.MessageGroupId, 'default');
		await assert.rejects(sqs.send('later', {timeout: 1000}), /FIFO/);
	});
});
