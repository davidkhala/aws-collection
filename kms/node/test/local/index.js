import './env.js';
import assert from 'node:assert/strict';
import {AWSKMS} from '../../kms.js';

describe('kms (local)', function () {
	this.timeout(30000);
	const kms = new AWSKMS();

	after(() => kms.disconnect());

	it('key lifecycle: create, list, sign, verify, schedule deletion', async () => {
		const {KeyId} = await kms.createEC();
		assert.ok((await kms.list()).some(key => key.KeyId === KeyId));

		const {KeyState} = await kms.as(KeyId);
		assert.equal(KeyState, 'Enabled');

		const message = 'abc';
		const signature = await kms.sign(message);
		assert.ok(await kms.verify(message, signature));

		const {DeletionDate} = await kms.remove(KeyId);
		assert.ok(DeletionDate);
	});
});
