import './env.js';
import assert from 'node:assert/strict';
import {DynamoManager} from '../../manage.js';

describe('DynamoManager (dynamodb-local)', function () {
	this.timeout(30000);
	const TableName = `local-test-${Date.now()}`;
	const dynamo = new DynamoManager(TableName);
	dynamo.localhost();

	after(() => dynamo.disconnect());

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
