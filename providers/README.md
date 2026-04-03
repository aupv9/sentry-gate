# Keycloak Providers Folder

Thư mục này chứa các JAR file của Keycloak Federation Hub provider.

## Cách sử dụng

### 1. Build JAR file

Sử dụng script build:
```bash
build-and-deploy.bat
```

Hoặc build thủ công:
```bash
mvn clean package -DskipTests
copy target\keycloak-federation-hub-*.jar providers\
```

### 2. Build Docker image

```bash
docker-compose build keycloak
```

### 3. Start services

```bash
docker-compose up -d
```

## Cấu trúc

- File JAR sẽ được copy vào `/opt/keycloak/providers/` trong Docker container
- Keycloak sẽ tự động load provider khi khởi động

## Lưu ý

- Đảm bảo file JAR có tên đúng format: `keycloak-federation-hub-*.jar`
- Sau khi thay đổi JAR, cần rebuild Docker image
