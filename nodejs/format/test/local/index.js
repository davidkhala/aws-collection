import './env.js';
import assert from 'node:assert/strict';
import AWSClass from '../../index.js';

describe('base class (local)', function () {
	this.timeout(30000);

	it('ping', async () => {
		const {Account, Arn, UserId} = await new AWSClass().ping();
		assert.match(Account, /^\d{12}$/);
		assert.ok(Arn);
		assert.ok(UserId);
	});
});
