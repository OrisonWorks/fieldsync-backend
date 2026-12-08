package com.orisonworks.fieldsync.web;

/** Ready-to-run Swagger request bodies (for agent AG-001, key demo-key-ag-001). Running one twice shows DUPLICATE. */
final class ApiExamples {
    private ApiExamples() {
    }

    static final String ORDER_BATCH = """
            {
              "items": [
                {
                  "clientOrderId": "3f6c1f0e-8a52-4a4e-9a51-0c1d2e3f4a5b",
                  "agentId": "AG-001",
                  "deviceId": "DEV-LSK-01",
                  "merchantId": "MR-001",
                  "capturedAt": "2026-12-08T09:30:00Z",
                  "currency": "ZMW",
                  "lineItems": [
                    { "sku": "MAZOE-2L", "description": "Mazoe Orange 2L", "quantity": 6, "unitPrice": 68.50 },
                    { "sku": "BREAD-700", "description": "White bread 700g", "quantity": 10, "unitPrice": 27.00 }
                  ],
                  "payment": { "method": "MOBILE_MONEY", "status": "PAID", "amount": 681.00, "reference": "MTN-ABC123" }
                },
                {
                  "clientOrderId": "7b1e2d3c-4f5a-4b6c-8d7e-9f0a1b2c3d4e",
                  "agentId": "AG-001",
                  "deviceId": "DEV-LSK-01",
                  "merchantId": "MR-002",
                  "capturedAt": "2026-12-08T10:05:00Z",
                  "currency": "ZMW",
                  "lineItems": [
                    { "sku": "MEALIE-25", "description": "Breakfast mealie meal 25kg", "quantity": 2, "unitPrice": 285.00 }
                  ],
                  "payment": { "method": "CREDIT", "status": "PARTIAL", "amount": 300.00 }
                }
              ]
            }""";

    static final String KYC_BATCH = """
            {
              "items": [
                {
                  "clientRecordId": "a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d",
                  "agentId": "AG-001",
                  "deviceId": "DEV-LSK-01",
                  "capturedAt": "2026-12-08T11:00:00Z",
                  "fullName": "Mutale Chisenga",
                  "nrcNumber": "456789/10/1",
                  "phone": "+260971234567",
                  "dateOfBirth": "1992-06-21",
                  "address": "House 7, Chilenje South, Lusaka",
                  "gpsLat": -15.4471,
                  "gpsLng": 28.3156,
                  "idPhotoRef": "kyc/mutale-chisenga-nrc.jpg"
                }
              ]
            }""";

    static final String COLLECTION_BATCH = """
            {
              "items": [
                {
                  "clientRecordId": "c0ffee00-1234-4abc-9def-0123456789ab",
                  "agentId": "AG-001",
                  "deviceId": "DEV-LSK-01",
                  "collectedAt": "2026-12-08T12:15:00Z",
                  "loanAccountId": "LN-2026-0102",
                  "borrowerName": "Mutale Chisenga",
                  "amount": 250.00,
                  "currency": "ZMW",
                  "method": "MOBILE_MONEY",
                  "receiptNo": "AIRTEL-QX12345"
                }
              ]
            }""";
}
