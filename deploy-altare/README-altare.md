# Altare 部署
镜像：ghcr.io/jianzhidui/secondhand-books:latest（公开包，Altare 填此地址）
构建：把本目录 .github/workflows/docker-ghcr.yml 放到仓库根 .github/workflows/，Dockerfile 路径 deploy-altare/Dockerfile，仓库需含 backend/ frontend/ deploy-altare/；push main 自动构建推 GHCR，首次需在 GitHub Packages 把包设为 Public。
Altare：创建免费 MySQL 建库 secondhand_books 并执行 backend/db/schema.sql；创建 Docker 应用填镜像，端口 8080，内存>=512MB；环境变量按 env.example 在控制台填，密钥不进代码/镜像。
验证：打开应用域名应见首页，/api/health 返回 ok。
