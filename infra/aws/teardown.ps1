<#
.SYNOPSIS
  Empties ECR repositories and deletes the CloudFormation stack to avoid ongoing AWS charges.
#>
param(
    [string]$Region = "ap-south-1",
    [string]$StackName = "notification-service-ecs"
)

$ErrorActionPreference = "Stop"

Write-Host "1/3 Emptying ECR repositories so CloudFormation can delete them cleanly..."
$Repos = @("notification-api", "notification-processor", "channel-worker", "audit-service")
foreach ($repo in $Repos) {
    $digests = aws ecr list-images --region $Region --repository-name $repo --query "imageIds[].imageDigest" --output text 2>$null
    if ($LASTEXITCODE -eq 0 -and $digests) {
        foreach ($digest in ($digests -split "\s+" | Where-Object { $_ })) {
            aws ecr batch-delete-image --region $Region --repository-name $repo --image-ids "imageDigest=$digest" | Out-Null
        }
        Write-Host "Emptied ECR repo: $repo"
    }
}

Write-Host "2/3 Deleting CloudFormation stack $StackName..."
aws cloudformation delete-stack --region $Region --stack-name $StackName

Write-Host "3/3 Waiting for stack deletion to complete..."
aws cloudformation wait stack-delete-complete --region $Region --stack-name $StackName
Write-Host "Teardown complete! All AWS ECS/ALB/ECR/VPC/EC2 resources deleted."
