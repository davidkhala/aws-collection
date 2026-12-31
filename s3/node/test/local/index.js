import assert from 'node:assert/strict';
import S3 from '../../s3.js';
import {LocalStackController} from '../../test-utils/localstack.js';

describe('S3 (local)', function () {
	this.timeout(300000);
	const localstack = new LocalStackController();
	const bucket = `local-test-${Date.now()}`;
	let s3;
	const names = async () => (await s3.listBuckets()).Buckets.map(({Name}) => Name);

	before(async () => {
		await localstack.start();
		s3 = new S3();
	});
	after(async () => {
		await s3.disconnect();
		await localstack.stop();
	});

	it('bucket lifecycle: create, list, delete', async () => {
		await s3.createBucket(bucket);
		assert.ok((await names()).includes(bucket));

		await s3.deleteBucket(bucket);
		assert.ok(!(await names()).includes(bucket));
	});
});
