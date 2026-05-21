# Selfie Score Application

This application is a proxy for the **Trusting Social Vision Score API**. It provides a simplified interface to upload images and retrieve vision scores using Trusting Social's HMAC-based authentication.

## 📋 Requirements

To run this application, you need:
1. **Java 21** (The project is configured for Java 21).
2. **Maven** to build and run the application.
3. **Trusting Social API Credentials**: An `access-key-id` and `access-key-secret` provided by Trusting Social to authenticate the API requests.

## 🚀 How It Works

The application acts as a gateway to Trusting Social's image processing services. It handles the complex HMAC signature generation and RFC3339 timestamping required for authentication.

### 1. Authentication Mechanism
Trusting Social uses HMAC SHA256 signature-based authentication. The application generates this signature dynamically for each request using:
- HTTP Method (`POST`)
- API Path (`/v1/images` or `/v1/vision_score`)
- Current Timestamp in RFC3339 format
- Your `AccessKeySecret`

### 2. API Endpoints

The application exposes the following REST APIs:

#### A. Upload an Image (`POST /api/selfie-score/upload`)
Uploads a physical image file to Trusting Social's storage.
- **Content-Type**: `multipart/form-data`
- **Form Data**:
    - `file`: The image file to upload.
    - `label`: (Optional) Defaults to `portrait`.

**cURL Example:**
```bash
curl --location 'http://localhost:8080/api/selfie-score/upload' \
--form 'file=@"/path/to/your/image.jpeg"' \
--form 'label="portrait"'
```

#### B. Process an Image (`POST /api/selfie-score/process`)
Calculates the vision score for an already uploaded image using the UUID returned from the upload endpoint.
- **Content-Type**: `application/json`
- **Payload:**
```json
{
  "id": "trusting-social-image-uuid"
}
```

**cURL Example:**
```bash
curl --location 'http://localhost:8080/api/selfie-score/process' \
--header 'Content-Type: application/json' \
--data '{
    "id": "a18848a4-0651-4c1d-bf94-8cf4552d470b"
}'
```

## 🛠️ Setup & Execution

1. Update `src/main/resources/application.yaml` with your Trusting Social API credentials (`access-key-id` and `access-key-secret`).
2. This repository includes a local Maven JVM config at `.mvn/jvm.config` that forces Maven to use the Windows certificate store. This is required when your network intercepts HTTPS traffic with a corporate proxy or SSL inspection appliance.
3. Run the application using Maven:
   ```bash
   ./mvnw spring-boot:run
   ```
4. Use an API client (like Postman or cURL) to upload images and retrieve scores.
