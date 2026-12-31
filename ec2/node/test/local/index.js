import './env.js';
import assert from 'node:assert/strict';
import {RunInstancesCommand, TerminateInstancesCommand} from '@aws-sdk/client-ec2';
import EC2 from '../../index.js';

describe('ec2 (local)', function () {
	this.timeout(30000);
	const ec2 = new EC2();

	after(() => ec2.disconnect());

	it('list regions', async () => {
		const regions = await ec2.regions();
		assert.ok(regions.includes('us-east-1'));
	});

	it('list instances filtered by instance type', async () => {
		const {Instances} = await ec2.sendCommand({
			ImageId: 'ami-12345678', InstanceType: 't3.xlarge', MinCount: 1, MaxCount: 1
		}, RunInstancesCommand);
		const [{InstanceId}] = Instances;
		try {
			const result = await ec2.list({'instance-type': ['t3.xlarge']});
			assert.ok(result.some(instance => instance.InstanceId === InstanceId));
		} finally {
			await ec2.sendCommand({InstanceIds: [InstanceId]}, TerminateInstancesCommand);
		}
	});
});
