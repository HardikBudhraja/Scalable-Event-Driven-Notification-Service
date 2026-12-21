# AWS ECS Fargate Deployment Guide (SAA-C03 Aligned)

This folder deploys the entire **Scalable Notification Service** onto AWS using **CloudFormation + ECS Fargate + ALB + ECR + CloudWatch Logs**.

## Architecture Decisions (Interview Talking Points)
1. **ALB Path-Based Routing (`HttpListener`):**
   - `/api/v1/audits*` routes to `Audit-Service` (`8086`).
   - All other paths (`/api/v1/template*`, `/api/v1/notification*`, `/api/v1/preferences*`) route to `Notification-API-Service` (`8080`).
   - `Notification-Processor` and `Channel-Worker` have **no public ALB route**; they only pull messages asynchronously from Kafka.
2. **Security Group Chaining:**
   - `AlbSecurityGroup` allows inbound `80` from `0.0.0.0/0`.
   - `EcsTasksSecurityGroup` allows `8080` and `8086` **only from `AlbSecurityGroup`** (never directly from the internet).
3. **IAM Task Execution Role vs. Task Role:**
   - `EcsTaskExecutionRole` grants the ECS agent permission to pull ECR images and write logs to CloudWatch.
   - `EcsTaskRole` is the runtime identity for the application container itself (least-privilege boundary if adding AWS SES/SQS later).
4. **Cost Optimization for Portfolio Demos:**
   - Uses public subnets + `AssignPublicIp: ENABLED` instead of Private Subnets + NAT Gateway (saving ~\$32/month while keeping tasks protected behind SG chaining).
   - Uses external free/serverless tiers for MongoDB Atlas (M0), Redis (Upstash/ElastiCache), and Kafka (Redpanda/Confluent Cloud).

## Quick Deploy
```powershell
.\infra\aws\deploy.ps1 `
  -MongoUri "mongodb+srv://<user>:<pass>@cluster.mongodb.net/notification-service" `
  -RedisHost "<your-redis-host>" `
  -KafkaBootstrapServers "<your-kafka-bootstrap>"
```

## Pause Without Deleting (Scale to Zero)
Set `DesiredCount=0` on the stack to stop Fargate vCPU billing while keeping ALB/ECR intact.

## Full Teardown (Zero Ongoing Cost)
```powershell
.\infra\aws\teardown.ps1
```
