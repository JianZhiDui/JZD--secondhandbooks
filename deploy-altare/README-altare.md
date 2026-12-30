# Altare 部署
镜像：ghcr.io/jianzhidui/secondhand-books:latest（公开包，Altare 填此地址）
构建：仓库根 .github/workflows/docker-ghcr.yml，Dockerfile 路径 deploy-altare/Dockerfile；push main 自动构建推 GHCR。
Altare：创建免费 MySQL 并绑定应用，平台自动注入 MYSQL_HOST/MYSQL_PORT/MYSQL_USER/MYSQL_PASSWORD/MYSQL_DATABASE；应用默认 SSL（sslMode=REQUIRED）、空库首次启动自动建表（JPA_DDL_AUTO=update），无需手动执行 schema.sql。端口默认 8080（平台注入 PORT 时自动跟随）。
可选环境变量见 env.example：JWT_SECRET 不填用演示默认值，邮件默认演示模式（配 QQ SMTP 后设 MAIL_DEMO_MODE=false），OSS 密钥不填图片走本地兜底，ADMIN_INITIAL_PASSWORD 不填不创建管理员。密钥不进代码/镜像。
验证：打开应用域名应见首页，/api/health 返回 ok。
