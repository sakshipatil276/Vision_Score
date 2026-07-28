package com.bacl.selfie_score.service;

import com.bacl.selfie_score.exception.TrustVisionException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.apache.commons.codec.binary.Hex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;


@Service
@RequiredArgsConstructor
public class VisionScoreService {
    private static final Logger log = LoggerFactory.getLogger(VisionScoreService.class);
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    @Value("${TRUSTING_SOCIAL_ENDPOINT}")
    private String baseUrl;

    @Value("${trustvision.access-key}")
    private String accessKey;

    @Value("${trustvision.secret-key}")
    private String secretKey;

    @Value("${trustvision.enable-encryption:true}")
    private boolean encryptionEnabled;
    @Value("${trustvision.selfie-type}")
    private String selfieType;

    @Value("${SELFIE_SCORE_API_SUBDOMAIN}")
    private String apiPath;


    /**
     * TrustVision AES encryption uses a 16-byte IV containing zero values.
     */
    private static final byte[] ZERO_IV = new byte[16];

    /**
     * Main TrustVision Vision Score API flow.
     * Steps:
     * 1. Convert request object to JSON.
     * 2. Encrypt payload if enabled.
     * 3. Generate request signature.
     * 4. Send request.
     * 5. Decrypt response if required.
     */
    public JsonNode processVisionScore(String base64) {
        String transactionId = UUID.randomUUID().toString();

        try {
            log.info("Vision score processing started.");
            Map<String, Object> requestPayload = Map.of(
                    "images",
                    List.of(
                            Map.of("base64", base64)
                    ),
                    "selfie_type",
                    selfieType
            );
            String requestJson = objectMapper.writeValueAsString(requestPayload);
//            String apiPath = "/v1/vision_score";

            String finalBody = requestJson;
            String contentMD5 = "";

            /*
             * Encrypt request payload when encryption is enabled.
             */
            if (encryptionEnabled) {

                String encryptedPayload = encryptPayload(requestJson);

                finalBody = objectMapper.writeValueAsString(
                        Map.of("payload", encryptedPayload)
                );

                contentMD5 = generateMD5(finalBody);
            }

            String timestamp = generateTimestamp();

            /*
             * Signature payload format:
             *
             * POST
             * API_PATH
             * TIMESTAMP
             * CONTENT_MD5(optional)
             */
            log.debug("Generating TrustVision request signature");
            StringBuilder signaturePayload = new StringBuilder();

            signaturePayload
                    .append("POST")
                    .append("\n")
                    .append(apiPath)
                    .append("\n")
                    .append(timestamp);

            if (encryptionEnabled) {
                signaturePayload
                        .append("\n")
                        .append(contentMD5);
            }

            String signature = generateSignature(
                    signaturePayload.toString()
            );

            HttpHeaders headers = buildRequestHeaders(
                    signature,
                    timestamp,
                    contentMD5
            );

            String requestId = UUID.randomUUID().toString();
            String requestId2 = UUID.randomUUID().toString();

            log.info(
                    "TrustVision API request initiated. TransactionId={}, RequestId={}, EncryptionEnabled={}",
                    transactionId,
                    requestId,
                    encryptionEnabled
            );

            headers.set("X-TV-Transaction", transactionId);
            headers.set("X-Request-ID", requestId);
            headers.set("X-Request-ID2", requestId2);

            HttpEntity<String> entity = new HttpEntity<>(
                    finalBody,
                    headers
            );

            ResponseEntity<String> response =
                    callTrustVisionAPI(
                            finalBody,
                            headers,
                            apiPath
                    );


            log.info(
                    "TrustVision API response received. TransactionId={}, StatusCode={}",
                    transactionId,
                    response.getStatusCode()
            );


            JsonNode result = decryptTrustVisionResponse(
                    response,
                    transactionId,
                    requestId,
                    requestId2
            );

            if (result.has("errors")) {

                String errorResponse =
                        result.get("errors").toString();


                log.error(
                        "TrustVision business validation failed. TransactionId={}, Error={}",
                        transactionId,
                        errorResponse
                );


                throw new TrustVisionException(
                        "TrustVision API validation failed",
                        errorResponse
                );
            }
            log.info(
                    "Vision score processing completed successfully. TransactionId={}",
                    transactionId
            );
            return result;

        } catch (TrustVisionException exception) {
            log.error(
                    "TrustVision processing failed. TransactionId={}, Error={}",
                    transactionId,
                    exception.getMessage()
            );
            throw exception;
        } catch (HttpStatusCodeException exception) {

            String errorResponse =
                    exception.getResponseBodyAsString();

            log.error(
                    "TrustVision HTTP error. StatusCode={}, ResponseBody={}",
                    exception.getStatusCode(),
                    exception.getResponseBodyAsString()
            );

            throw new TrustVisionException(
                    "TrustVision API returned failure response",
                    errorResponse,
                    exception
            );
        } catch (Exception exception) {

            log.error(
                    "Unexpected error while processing TrustVision vision score. TransactionId={}",
                    transactionId,
                    exception
            );

            throw new TrustVisionException(
                    "Unable to process TrustVision vision score",
                    exception
            );
        }
    }

    /**
     * Creates TrustVision API request headers.
     */
    private HttpHeaders buildRequestHeaders(
            String signature,
            String timestamp,
            String contentMD5
    ) {

        HttpHeaders headers = new HttpHeaders();

        headers.setContentType(MediaType.APPLICATION_JSON);

        headers.set(
                "Authorization",
                "TV " + accessKey + ":" + signature
        );

        headers.set(
                "X-TV-Timestamp",
                timestamp
        );

        /*
         * Response encryption support.
         */
        headers.set(
                "X-TV-Accept-Encrypted",
                "true"
        );

        if (encryptionEnabled) {

            headers.set(
                    "Content-MD5",
                    contentMD5
            );

            headers.set(
                    "X-TV-Encrypted",
                    "true"
            );

            headers.set(
                    "X-TV-Encrypt-Alg",
                    "AES-CBC"
            );
        }

        return headers;
    }

    /**
     * Encrypts payload using AES-256-CBC.
     */
    private String encryptPayload(String plainText) throws Exception {

        String aesKey = buildAESKey();

        Cipher cipher = Cipher.getInstance(
                "AES/CBC/PKCS5Padding"
        );

        SecretKeySpec keySpec = new SecretKeySpec(
                aesKey.getBytes(StandardCharsets.UTF_8),
                "AES"
        );

        cipher.init(
                Cipher.ENCRYPT_MODE,
                keySpec,
                new IvParameterSpec(ZERO_IV)
        );

        byte[] encrypted = cipher.doFinal(
                plainText.getBytes(StandardCharsets.UTF_8)
        );

        return Hex.encodeHexString(encrypted)
                .toUpperCase();
    }

    /**
     * Builds AES key from TrustVision secret key.
     */
    private String buildAESKey() {

        return secretKey.substring(0, 16)
                +
                secretKey.substring(secretKey.length() - 16);
    }
    /**
     * Generates MD5 hash of request body.
     *
     * TrustVision expects Base64 encoded MD5 value.
     */
    private String generateMD5(String body) throws Exception {

        MessageDigest digest = MessageDigest.getInstance("MD5");

        byte[] hash = digest.digest(
                body.getBytes(StandardCharsets.UTF_8)
        );

        return Base64.getEncoder()
                .encodeToString(hash);
    }


    /**
     * Generates request timestamp in TrustVision format.
     */
    private String generateTimestamp() {

        return OffsetDateTime.now()
                .format(
                        DateTimeFormatter.ofPattern(
                                "yyyy-MM-dd'T'HH:mm:ssXXX"
                        )
                );
    }

    /**
     * Generates HMAC SHA256 signature.
     */
    private String generateSignature(String data) throws Exception {

        Mac mac = Mac.getInstance("HmacSHA256");

        SecretKeySpec secretKeySpec = new SecretKeySpec(
                secretKey.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        );

        mac.init(secretKeySpec);

        byte[] signature = mac.doFinal(
                data.getBytes(StandardCharsets.UTF_8)
        );

        return Base64.getEncoder()
                .encodeToString(signature);
    }

    /**
     * Handles TrustVision response.
     *
     * Response can be:
     * 1. Normal JSON response.
     * 2. Encrypted JSON response.
     */
    private JsonNode decryptTrustVisionResponse(
            ResponseEntity<String> response,
            String transactionId,
            String requestId,
            String requestId2
    ) throws Exception {

        verifyResponseSignature(response);

        String encryptedHeader =
                response.getHeaders()
                        .getFirst("X-TV-Encrypted");

        /*
         * Return normal JSON response.
         */
        if (!"true".equalsIgnoreCase(encryptedHeader)) {

            return objectMapper.readTree(
                    response.getBody()
            );
        }

        /*
         * Determine encryption key generation strategy.
         */
        String keyType = nullToEmpty(
                response.getHeaders()
                        .getFirst("X-TV-Encrypt-Key-Type")
        ).toLowerCase();

        String encryptionKey;

        switch (keyType) {

            case "static":

                encryptionKey = buildStaticKey();
                break;


            case "x-request-id":

                encryptionKey = generateDynamicKey(requestId);
                break;


            case "x-request-id2":

                encryptionKey = generateDynamicKey(requestId2);
                break;


            default:

                encryptionKey = generateDynamicKey(transactionId);
                break;
        }

        /*
         * Expected encrypted response format:
         *
         * {
         *     "data":"HEX_VALUE"
         * }
         */
        JsonNode responseWrapper = objectMapper.readTree(
                response.getBody()
        );

        String encryptedData =
                responseWrapper.get("data")
                        .asText();

        byte[] decryptedBytes = decryptAES(
                encryptedData,
                encryptionKey
        );

        String decryptedJson = new String(
                decryptedBytes,
                StandardCharsets.UTF_8
        );

        try {

            return objectMapper.readTree(
                    decryptedJson
            );

        } catch (Exception exception) {

            log.error(
                    "Unable to parse TrustVision decrypted response"
            );

            throw new TrustVisionException(
                    "Invalid TrustVision encrypted response",
                    exception
            );
        }
    }

    /**
     * Builds static response encryption key.
     */
    private String buildStaticKey() {

        return secretKey.substring(0, 16)
                +
                secretKey.substring(secretKey.length() - 16);
    }

    /**
     * Builds dynamic AES key using request identifiers.
     */
    private String generateDynamicKey(String dynamicValue) {

        if (dynamicValue == null || dynamicValue.isEmpty()) {

            dynamicValue =
                    secretKey.substring(secretKey.length() - 16);
        }

        while (dynamicValue.length() < 16) {

            dynamicValue += dynamicValue;
        }

        if (dynamicValue.length() > 16) {

            dynamicValue = dynamicValue.substring(0, 16);
        }

        return secretKey.substring(0, 16)
                +
                dynamicValue;
    }

    /**
     * AES CBC decryption.
     */
    private byte[] decryptAES(
            String encryptedHex,
            String key
    ) throws Exception {

        Cipher cipher = Cipher.getInstance(
                "AES/CBC/PKCS5Padding"
        );

        SecretKeySpec keySpec = new SecretKeySpec(
                key.getBytes(StandardCharsets.UTF_8),
                "AES"
        );

        cipher.init(
                Cipher.DECRYPT_MODE,
                keySpec,
                new IvParameterSpec(ZERO_IV)
        );

        return cipher.doFinal(
                Hex.decodeHex(encryptedHex)
        );
    }

    /**
     * Validates TrustVision response signature.
     */
    private void verifyResponseSignature(
            ResponseEntity<String> response
    ) throws Exception {

        String serverSignature =
                response.getHeaders()
                        .getFirst("X-TV-Signature");

        /*
         * Signature validation is skipped
         * when header is not provided.
         */
        if (serverSignature == null
                || serverSignature.isEmpty()) {

            return;
        }

        String expectedSignature =
                generateSignature(
                        response.getBody()
                );

        if (!expectedSignature.equals(serverSignature)) {

            throw new TrustVisionException(
                    "TrustVision response signature validation failed"
            );
        }
    }

    /**
     * Removes query parameters from URL path.
     */
    private String stripQuery(String path) {

        int queryIndex = path.indexOf("?");

        return queryIndex >= 0
                ? path.substring(0, queryIndex)
                : path;
    }

    /**
     * Converts null strings into empty strings.
     */
    private String nullToEmpty(String value) {

        return value == null
                ? ""
                : value.trim();
    }

    private ResponseEntity<String> callTrustVisionAPI(
            String body,
            HttpHeaders headers,
            String apiPath
    ) {

        try {

            HttpEntity<String> entity =
                    new HttpEntity<>(
                            body,
                            headers
                    );


            return restTemplate.exchange(
                    baseUrl + apiPath,
                    HttpMethod.POST,
                    entity,
                    String.class
            );


        } catch (HttpStatusCodeException exception) {

            throw exception;


        } catch (Exception exception) {

            throw new TrustVisionException(
                    "Unable to connect with TrustVision service",
                    exception
            );
        }
    }
}