import assert from 'node:assert/strict';
import {DynamoManager} from '../../manage.js';
import {DynamoDBLocalController} from '../../test-utils/dynamodb-local.js';

describe('DynamoManager (dynamodb-local)', function () {
	this.timeout(300000);
	const controller = new DynamoDBLocalController();
	const TableName = `local-test-${Date.now()}`;
	let dynamo;

	before(async () => {
		await controller.start();
		dynamo = new DynamoManager(TableName);
		dynamo.localhost(controller.port);
	});
	after(async () => {
		await dynamo.disconnect();
		await controller.stop();
	});

	it('table lifecycle: create, get, delete', async () => {
		await dynamo.createSync([
			{name: 'a', type: 'string', keyType: 'partition'},
			{name: 'b', type: 'number', keyType: 'sort'}
		]);

		const table = await dynamo.get();
		assert.equal(table.TableName, TableName);
		assert.equal(table.TableStatus, 'ACTIVE');
		assert.deepEqual(table.KeySchema, [
			{AttributeName: 'a', KeyType: 'HASH'},
			{AttributeName: 'b', KeyType: 'RANGE'}
		]);

		await dynamo.delete();
		await assert.rejects(dynamo.get(), {name: 'ResourceNotFoundException'});
	});
});
