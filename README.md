# ICU Signal Receiver

以 Java 21 與 Spring Boot 建置的生理訊號接收後端。外部設備可透過 TCP/IP 傳送換行分隔的 JSON，系統會驗證並儲存血壓、脈搏與心率資料，同時提供 REST API 查詢。

## 專題重點

- 原生 TCP/IP `ServerSocket` 接收外部設備資料
- 固定大小執行緒池，同時處理多個設備連線
- 管理伺服器啟停、客戶端逾時、斷線與資源釋放
- 對格式錯誤、數值異常、網路與後端例外分層處理
- Spring Data JPA + H2 後端資料處理與儲存
- REST API 查詢全部資料或指定設備最近 50 筆資料
- 多設備模擬器與 TCP 整合測試

## 架構

```text
External devices / simulator
          │ TCP :9090 (newline-delimited JSON)
          ▼
TcpVitalSignsServer ── fixed worker thread pool
          │
          ▼
VitalSignsService ── validation / timestamp processing
          │
          ▼
Spring Data JPA ── H2 database
          │
          └── REST API :8080
```

## 資料格式

每一行是一筆 JSON：

```json
{"deviceId":"ICU-001","systolic":118,"diastolic":76,"pulse":72,"heartRate":71,"timestamp":"2026-08-30T10:15:30"}
```

## 執行方式

需求：Java 21。

```bash
./mvnw test
./mvnw -pl receiver spring-boot:run
```

在另一個終端啟動模擬器；預設會建立 3 個設備連線，每個設備傳送 5 筆資料：

```bash
./mvnw -pl simulator exec:java -Dexec.mainClass=com.example.icu.simulator.IcuDeviceSimulator
```

模擬器參數依序為 `host port deviceCount samplesPerDevice intervalMs`。

## REST API

```text
POST /api/vital-signs
GET  /api/vital-signs
GET  /api/vital-signs/latest?deviceId=ICU-001&limit=50
```

`latest` 的 `limit` 可省略，預設 50 筆、最多 500 筆，依時間由新到舊排列。資料驗證失敗時 `POST` 會回傳 `400` 與錯誤訊息，例如 `{"error":"systolic must be between 60 and 260"}`。

接收端啟動後可以直接試：

```bash
curl -X POST http://localhost:8080/api/vital-signs \
  -H "Content-Type: application/json" \
  -d '{"deviceId":"ICU-001","systolic":118,"diastolic":76,"pulse":72,"heartRate":71}'

curl "http://localhost:8080/api/vital-signs/latest?deviceId=ICU-001&limit=10"
```

## 資料驗證

進入資料庫之前會先檢查，超出範圍的資料會被拒絕（REST 回傳 400，TCP 端會略過該筆並繼續處理後面的資料）：

| 欄位 | 範圍 |
| --- | --- |
| `deviceId` | 必填，不可空白 |
| `systolic`（收縮壓） | 60 – 260 |
| `diastolic`（舒張壓） | 30 – 160，且必須小於收縮壓 |
| `pulse`（脈搏） | 20 – 250 |
| `heartRate`（心率） | 20 – 250 |

## 測試

- `TcpVitalSignsServerIntegrationTest`：啟動隨機 TCP 連接埠，建立真實 socket 連線、送出 JSON，並驗證後端資料庫已正確儲存內容。
- `VitalSignsControllerTest`：用 MockMvc 驗證 `POST` 成功回 201、數值超出範圍回 400，以及 `latest` 的 `limit` 與排序。
- `VitalSignsPayloadTest`：資料驗證規則的單元測試（含邊界值）。

## 目前限制

- 使用 H2 記憶體資料庫，服務重啟後資料會清空；要保留資料需改接 MySQL 或 PostgreSQL。
- REST API 與 TCP 接收端都沒有身分驗證，TCP 預設綁定 `0.0.0.0`，目前只適合在本機或內網示範。
