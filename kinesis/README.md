# On-Demand Mode
AWS automatically manages and scales the underlying shards
- On-demand 会根据历史峰值自动扩容，但如果流量在短时间内超过最近峰值的 2 倍，仍可能出现 throttling

# Provisioned Mode
Provisioned Mode does not auto-scale.
- we must explicitly set the throughput by defining the number of shards (Shard Count) our stream will consist of, each shard providing a specified capacity.
