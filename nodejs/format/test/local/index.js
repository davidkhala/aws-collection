import assert from 'node:assert/strict';
import AWSClass from '../../index.js';
import {LocalStackController} from '../../test-utils/localstack.js';

describe('base class (local)', function () {
	this.timeout(300000);
	const localstack = new LocalStackController();

	before(() => localstack.start());
	after(() => localstack.stop());

	it('ping', async () => {
		const {Account, Arn, UserId} = await new AWSClass().ping();
		assert.match(Account, /^\d{12}$/);
		assert.ok(Arn);
		assert.ok(UserId);
	});
});
