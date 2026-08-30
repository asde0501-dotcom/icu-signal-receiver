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
GET  /api/vital-signs/latest?deviceId=ICU-001
```

## 測試

`TcpVitalSignsServerIntegrationTest` 會啟動隨機 TCP 連接埠，建立真實 socket 連線、送出 JSON，並驗證後端資料庫已正確儲存內容。
