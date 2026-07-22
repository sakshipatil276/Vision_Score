package com.bacl.selfie_score.service;

import com.bacl.selfie_score.dto.VisionScoreRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;

import org.apache.commons.codec.binary.Hex;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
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
import java.util.UUID;


@Service
@RequiredArgsConstructor
public class VisionScoreService {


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



    private static final byte[] ZERO_IV =
            new byte[16];


    /**
     * Main TrustVision API flow
     */
    public JsonNode  processVisionScore(
            VisionScoreRequest request
    ) {


        try {


            /*
             * Step 1
             * Convert request object to JSON
             */

            String requestJson =
                    objectMapper.writeValueAsString(request);



            String apiPath =
                    "/v1/vision_score";


            String finalBody =
                    requestJson;



            String contentMD5 = "";



            /*
             * Step 2
             * Encrypt request body
             */

            if(encryptionEnabled){


                String encryptedPayload =
                        encryptPayload(requestJson);



                finalBody =
                        objectMapper.writeValueAsString(
                                java.util.Map.of(
                                        "payload",
                                        encryptedPayload
                                )
                        );



                /*
                 * Step 3
                 * Generate MD5
                 */

                contentMD5 =
                        generateMD5(finalBody);

            }



            /*
             * Step 4
             * Timestamp
             */

            String timestamp =
                    generateTimestamp();




            /*
             * Step 5
             * Create signature string
             */


            StringBuilder signaturePayload =
                    new StringBuilder();


            signaturePayload
                    .append("POST")
                    .append("\n")
                    .append(apiPath)
                    .append("\n")
                    .append(timestamp);



            if(encryptionEnabled){

                signaturePayload
                        .append("\n")
                        .append(contentMD5);

            }



            String signature =
                    generateSignature(
                            signaturePayload.toString()
                    );




            /*
             * Step 6
             * Prepare Headers
             */


            HttpHeaders headers =
                    new HttpHeaders();


            headers.setContentType(
                    MediaType.APPLICATION_JSON
            );


            headers.set(
                    "Authorization",
                    "TV "
                            +
                            accessKey
                            +
                            ":"
                            +
                            signature
            );


            headers.set(
                    "X-TV-Timestamp",
                    timestamp
            );



            String transactionId =
                    UUID.randomUUID()
                            .toString();


            headers.set(
                    "X-TV-Transaction",
                    transactionId
            );



            if(encryptionEnabled){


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



            /*
             * Tell TrustVision
             * we can decrypt response
             */

            headers.set(
                    "X-TV-Accept-Encrypted",
                    "true"
            );




            /*
             * Step 7
             * Create HTTP Request
             */
            HttpEntity<String> entity =
                    new HttpEntity<>(
                            finalBody,
                            headers
                    );




            /*
             * Step 8
             * Call TrustVision
             */


            ResponseEntity<String> response =
                    restTemplate.exchange(
                            baseUrl + apiPath,
                            HttpMethod.POST,
                            entity,
                            String.class
                    );



            return decryptTrustVisionResponse(response);

        }
        catch(Exception e){

            throw new RuntimeException(
                    "TrustVision vision score API failed",
                    e
            );

        }

    }





    /**
     * AES-256-CBC encryption
     *
     * Same as TrustVision sample
     */
    private String encryptPayload(
            String plainText
    )
            throws Exception {



        String aesKey =
                secretKey.substring(0,16)
                        +
                        secretKey.substring(
                                secretKey.length()-16
                        );



        Cipher cipher =
                Cipher.getInstance(
                        "AES/CBC/PKCS5Padding"
                );



        SecretKeySpec keySpec =
                new SecretKeySpec(
                        aesKey.getBytes(
                                StandardCharsets.UTF_8
                        ),
                        "AES"
                );



        cipher.init(
                Cipher.ENCRYPT_MODE,
                keySpec,
                new IvParameterSpec(
                        ZERO_IV
                )
        );



        byte[] encrypted =
                cipher.doFinal(
                        plainText.getBytes(
                                StandardCharsets.UTF_8
                        )
                );



        return Hex.encodeHexString(
                encrypted
        ).toUpperCase();

    }





    /**
     * Generate MD5
     * Base64 encoded
     */
    private String generateMD5(
            String body
    )
            throws Exception {



        MessageDigest digest =
                MessageDigest.getInstance(
                        "MD5"
                );



        byte[] hash =
                digest.digest(
                        body.getBytes(
                                StandardCharsets.UTF_8
                        )
                );



        return Base64.getEncoder()
                .encodeToString(hash);

    }





    /**
     * Generate timestamp
     */
    private String generateTimestamp(){


        return OffsetDateTime.now()
                .format(
                        DateTimeFormatter.ofPattern(
                                "yyyy-MM-dd'T'HH:mm:ssXXX"
                        )
                );

    }





    /**
     * HMAC SHA256 Signature
     */
    private String generateSignature(
            String data
    )
            throws Exception {



        Mac mac =
                Mac.getInstance(
                        "HmacSHA256"
                );



        SecretKeySpec secret =
                new SecretKeySpec(
                        secretKey.getBytes(
                                StandardCharsets.UTF_8
                        ),
                        "HmacSHA256"
                );



        mac.init(secret);



        byte[] result =
                mac.doFinal(
                        data.getBytes(
                                StandardCharsets.UTF_8
                        )
                );



        return Base64.getEncoder()
                .encodeToString(result);

    }


    private JsonNode  decryptTrustVisionResponse(
            ResponseEntity<String> response
    ) throws Exception {

        verifyResponseSignature(response);

        String encrypted =
                response.getHeaders()
                        .getFirst("X-TV-Encrypted");



        /*
         * Normal JSON response
         */
        if(encrypted == null ||
                !"true".equalsIgnoreCase(encrypted)) {

            return objectMapper.readTree(
                    response.getBody()
            );
        }




        /*
         * Determine encryption key type
         */

        String keyType =
                nullToEmpty(
                        response.getHeaders()
                                .getFirst(
                                        "X-TV-Encrypt-Key-Type"
                                )
                ).toLowerCase();



        String finalKey;



        switch(keyType){


            case "static":


                finalKey =
                        buildStaticKey();

                break;



            case "x-request-id":


                String requestId =
                        response.getHeaders()
                                .getFirst(
                                        "X-Request-Id"
                                );


                finalKey =
                        generateDynamicKey(
                                requestId
                        );

                break;




            case "x-request-id2":


                String requestId2 =
                        response.getHeaders()
                                .getFirst(
                                        "X-Request-Id2"
                                );


                finalKey =
                        generateDynamicKey(
                                requestId2
                        );

                break;



            default:


                /*
                 * Transaction based key
                 */

                String transactionId =
                        response.getHeaders()
                                .getFirst(
                                        "X-TV-Transaction"
                                );


                finalKey =
                        generateDynamicKey(
                                transactionId
                        );

        }





        /*
         * Response format:
         *
         * {
         *    "data":"HEX_VALUE"
         * }
         */


        JsonNode wrapper =
                objectMapper.readTree(
                        response.getBody()
                );



        String encryptedData =
                wrapper.get("data")
                        .asText();




        byte[] decrypted =
                decryptAES(
                        encryptedData,
                        finalKey
                );



        String json =
                new String(
                        decrypted,
                        StandardCharsets.UTF_8
                );



        JsonNode result = objectMapper.readTree(json);

        System.out.println("===== DECRYPTED RESPONSE =====");
        System.out.println(result.toPrettyString());
        System.out.println("CLASS = " + result.getClass());

        return result;

    }

    private String buildStaticKey(){


        return secretKey.substring(0,16)
                +
                secretKey.substring(
                        secretKey.length()-16
                );

    }

    private String generateDynamicKey(
            String dynamicValue
    ){


        if(dynamicValue == null ||
                dynamicValue.isEmpty()){


            dynamicValue =
                    secretKey.substring(
                            secretKey.length()-16
                    );

        }



        while(dynamicValue.length() < 16){

            dynamicValue =
                    dynamicValue + dynamicValue;

        }



        if(dynamicValue.length() > 16){

            dynamicValue =
                    dynamicValue.substring(0,16);

        }




        return secretKey.substring(0,16)
                +
                dynamicValue;

    }

    private byte[] decryptAES(
            String encryptedHex,
            String key
    )
            throws Exception {



        Cipher cipher =
                Cipher.getInstance(
                        "AES/CBC/PKCS5Padding"
                );



        SecretKeySpec keySpec =
                new SecretKeySpec(
                        key.getBytes(
                                StandardCharsets.UTF_8
                        ),
                        "AES"
                );



        cipher.init(
                Cipher.DECRYPT_MODE,
                keySpec,
                new IvParameterSpec(
                        ZERO_IV
                )
        );



        return cipher.doFinal(
                Hex.decodeHex(
                        encryptedHex
                )
        );

    }
    private void verifyResponseSignature(
            ResponseEntity<String> response
    )
            throws Exception {



        String serverSignature =
                response.getHeaders()
                        .getFirst(
                                "X-TV-Signature"
                        );



        if(serverSignature == null ||
                serverSignature.isEmpty()){

            return;

        }



        String body =
                response.getBody();



        String expected =
                generateSignature(
                        body
                );



        if(!expected.equals(serverSignature)){


            throw new RuntimeException(
                    "TrustVision response signature mismatch"
            );

        }

    }
    private String stripQuery(
            String path
    ){


        int index =
                path.indexOf("?");


        return index >=0
                ?
                path.substring(0,index)
                :
                path;

    }

    private String signablePath(
            String apiPath
    ){


        String path =
                stripQuery(apiPath);



        int index =
                path.indexOf("/v1/");



        return index >=0
                ?
                path.substring(index)
                :
                path;

    }

    private String nullToEmpty(
            String value
    ){

        return value == null
                ?
                ""
                :
                value.trim();

    }

    private String header(
            ResponseEntity<?> response,
            String name
    ){

        String value =
                response.getHeaders()
                        .getFirst(name);


        return value == null
                ?
                ""
                :
                value;

    }
    private boolean headerEqualsIgnoreCase(
            ResponseEntity<?> response,
            String name,
            String expected
    ){


        return expected.equalsIgnoreCase(
                header(response,name)
        );

    }
}