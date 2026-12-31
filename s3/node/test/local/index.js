import './env.js';
import assert from 'node:assert/strict';
import S3 from '../../s3.js';

describe('S3 (local)', function () {
	this.timeout(30000);
	const s3 = new S3();
	const bucket = `local-test-${Date.now()}`;
	const names = async () => (await s3.listBuckets()).Buckets.map(({Name}) => Name);

	after(() => s3.disconnect());

	it('bucket lifecycle: create, list, delete', async () => {
		await s3.createBucket(bucket);
		assert.ok((await names()).includes(bucket));

		await s3.deleteBucket(bucket);
		assert.ok(!(await names()).includes(bucket));
	});
});
