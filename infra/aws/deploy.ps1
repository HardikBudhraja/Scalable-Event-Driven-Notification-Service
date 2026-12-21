<#
.SYNOPSIS
  Deploys CloudFormation infrastructure, pushes Docker images to ECR, and starts ECS Fargate services.
#>
param(
    [string]$Region = "ap-south-1",
    [string]$StackName = "notification-service-ecs",
    [Parameter(Mandatory = $true)][string]$MongoUri,
    [Parameter(Mandatory = $true)][string]$RedisHost,
    [int]$RedisPort = 6379,
    [Parameter(Mandatory = $true)][string]$KafkaBootstrapServers,
    [string]$MailHost = "localhost",
    [int]$MailPort = 1025
)

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path "$PSScriptRoot\..\.."
$AccountId = aws sts get-caller-identity --query Account --output text
$Registry = "$AccountId.dkr.ecr.$Region.amazonaws.com"

Write-Host "1/4 Deploying CloudFormation stack (DesiredCount=0 initially until images are pushed)..."
aws cloudformation deploy `
  --region $Region `
  --stack-name $StackName `
  --template-file "$PSScriptRoot\ecs-fargate-stack.yaml" `
  --capabilities CAPABILITY_IAM `
  --parameter-overrides `
    DesiredCount=0 `
    MongoUri="$MongoUri" `
    RedisHost="$RedisHost" `
    RedisPort=$RedisPort `
    KafkaBootstrapServers="$KafkaBootstrapServers" `
    MailHost="$MailHost" `
    MailPort=$MailPort

Write-Host "2/4 Logging into ECR ($Registry)..."
aws ecr get-login-password --region $Region | docker login --username AWS --password-stdin $Registry

$Services = @(
    @{ Dir = "Notification-API-Service"; Repo = "notification-api" },
    @{ Dir = "Notification-Processor";   Repo = "notification-processor" },
    @{ Dir = "Channel-Worker";           Repo = "channel-worker" },
    @{ Dir = "Audit-Service";            Repo = "audit-service" }
)

Write-Host "3/4 Building and pushing 4 microservice images..."
Push-Location $RepoRoot
try {
    foreach ($svc in $Services) {
        $uri = "$Registry/$($svc.Repo):latest"
        docker build -f "$($svc.Dir)/Dockerfile" -t $uri .
        docker push $uri
    }
} finally {
    Pop-Location
}

Write-Host "4/4 Scaling ECS Fargate services to DesiredCount=1..."
aws cloudformation deploy `
  --region $Region `
  --stack-name $StackName `
  --template-file "$PSScriptRoot\ecs-fargate-stack.yaml" `
  --capabilities CAPABILITY_IAM `
  --parameter-overrides `
    DesiredCount=1 `
    MongoUri="$MongoUri" `
    RedisHost="$RedisHost" `
    RedisPort=$RedisPort `
    KafkaBootstrapServers="$KafkaBootstrapServers" `
    MailHost="$MailHost" `
    MailPort=$MailPort

$AlbUrl = aws cloudformation describe-stacks --region $Region --stack-name $StackName --query "Stacks[0].Outputs[?OutputKey=='AlbDnsName'].OutputValue" --output text
Write-Host "Deployment complete! Public ALB URL: $AlbUrl"
