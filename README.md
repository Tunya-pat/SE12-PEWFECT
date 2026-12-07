# SE12-PEWFECT

Pewfect ใช้ Angular สำหรับหน้าเว็บ, Spring Boot สำหรับ REST API และ MongoDB สำหรับจัดเก็บข้อมูล

| โฟลเดอร์ | หน้าที่ |
| --- | --- |
| `frontend/src/app/features/` | หน้าจอแยกตามงาน เช่น สมัครสมาชิก, บัญชี, ศูนย์ช่วยเหลือ และส่วนผู้ดูแล |
| `frontend/src/app/core/api/` | เรียก API และกำหนดชนิดข้อมูลของแต่ละระบบ |
| `frontend/src/app/app.component.*` | การนำทางและสถานะบัญชีของแอป |
| `backend/src/main/java/com/example/project/` | Endpoint และกฎการทำงานแยกตามระบบ ดู [รายละเอียด Backend](backend/README.md) |
| `compose.yaml` | MongoDB สำหรับรันในเครื่อง |

## รันในเครื่อง Windows

เปิด Docker Desktop และใช้ PowerShell แยกสามหน้าต่าง เครื่องต้องมี Node.js, JDK 17 ขึ้นไป และ Maven

### 1. MongoDB — หน้าต่างที่ 1

เปิด Docker Desktop ให้ทำงานก่อน จากนั้น:

```powershell
cd D:\SE\project
docker compose up -d mongodb
docker compose ps
```

ถ้า `docker compose ps` แสดง service `mongodb` เป็น `Up` แปลว่าฐานข้อมูลทำงานที่ `localhost:27017` แล้ว ข้อมูลเก็บใน Docker volume `mongo_data` ถ้าใช้ MongoDB Server ในเครื่องและเปิดพอร์ต 27017 อยู่แล้ว ให้ข้าม Docker ได้

### 2. Backend — หน้าต่างที่ 2

```powershell
cd D:\SE\project\backend
mvn spring-boot:run
```

Backend เปิดที่ `http://localhost:8080` และใช้ฐานข้อมูล `project_db` ตาม `application.properties` ทดสอบเมื่อ Backend ทำงานแล้ว:

```powershell
Invoke-RestMethod http://localhost:8080/api/help/faqs
```

หากพบ `mvn : The term 'mvn' is not recognized` Maven ในเครื่องนี้อยู่ที่ `D:\SE\maven-mvnd-1.0.6-windows-amd64` ให้รันสองบรรทัดนี้ **ในหน้าต่าง Backend เดิม** ก่อน `mvn spring-boot:run`:

```powershell
$env:Path = 'D:\SE\maven-mvnd-1.0.6-windows-amd64\mvn\bin;' + $env:Path
mvn -version
```

การเพิ่ม PATH แบบนี้มีผลเฉพาะหน้าต่างที่รันคำสั่ง เมื่อเปิดหน้าต่างใหม่ต้องทำซ้ำ

### 3. Frontend — หน้าต่างที่ 3

```powershell
cd D:\SE\project\frontend
npm.cmd install
npm.cmd start
```

เปิด [http://localhost:4200](http://localhost:4200) Angular ส่งคำขอ `/api/*` ไปที่ Spring Boot พอร์ต 8080 ผ่าน `proxy.conf.json`

## การใช้งานหน้าที่เชื่อม Backend

- สมัครบัญชีลูกค้าหรือเจ้าของร้านด้วยอีเมล แล้วนำ OTP มายืนยัน ฝั่ง Backend เป็นผู้กำหนดสิทธิ์จากบัญชี
- ตั้งค่า `$env:PEWFECT_LOG_OTP = 'true'` ก่อนสั่งรัน Backend เมื่อต้องการทดสอบ OTP ในเครื่อง รหัสแสดงใน PowerShell ของ Backend
- ตั้งค่า `PEWFECT_OTP_WEBHOOK` เพื่อส่ง OTP ทางอีเมลผ่านบริการส่งอีเมลของโครงการ ดูรูปแบบคำขอใน [รายละเอียด Backend](backend/README.md)
- ผู้ดูแลระบบเข้าผ่าน [http://localhost:4200/?access=staff](http://localhost:4200/?access=staff) ใช้บัญชีที่เตรียมด้วย `PEWFECT_ADMIN_EMAIL` และ `PEWFECT_ADMIN_PASSWORD` ตามรายละเอียดใน Backend
- ทดสอบ Ticket ด้วยบัญชีลูกค้าหรือร้านค้า แล้วตอบกลับจากหน้า **Support Tickets** ของผู้ดูแลระบบ กลับมาที่ Ticket เดิมและกด **โหลดข้อความล่าสุด**
- เผยแพร่ FAQ จากหน้าหลังบ้านแล้วเปิดศูนย์ช่วยเหลือเพื่อดูผล หน้าค้นหาร้านอ่านเอกสารใน collection `shops`

### เข้าสู่ระบบและสมัครสมาชิกด้วย Google

สร้าง OAuth Client ประเภท **Web application** ใน Google Auth Platform แล้วเพิ่ม Authorized redirect URI `http://localhost:4200/api/account/google/callback` หากแอปใช้สถานะ Testing ให้เพิ่มบัญชี Google ที่จะใช้ทดสอบในรายชื่อ Test users

เปิด `backend/.env` แล้วกรอก `PEWFECT_GOOGLE_CLIENT_ID` และ `PEWFECT_GOOGLE_CLIENT_SECRET` จาก Google Cloud ด้วยรูปแบบ `KEY=value` จากนั้นเริ่ม Spring Boot ใหม่จากโฟลเดอร์ `backend` เพื่อให้โหลดไฟล์

```powershell
cd D:\SE\project\backend
mvn spring-boot:run
```

เปิด `http://localhost:4200` บัญชีใหม่ต้องเลือกประเภทลูกค้าหรือเจ้าของร้านและยอมรับข้อตกลงในหน้าสมัครสมาชิกก่อนกด **สมัครด้วย Google** หลังสมัครแล้วใช้ปุ่ม **เข้าสู่ระบบด้วย Google** ได้ บัญชีที่เคยสมัครด้วยรหัสผ่านให้เข้าสู่ระบบด้วยวิธีเดิม

ตอน deploy ให้ลงทะเบียน HTTPS callback ของเว็บ แล้วกำหนด URL เดียวกันผ่าน `PEWFECT_GOOGLE_REDIRECT_URI` โดยให้ Angular และ `/api` อยู่บน origin เดียวกัน เก็บ Client Secret ใน environment ของ Backend

## ตรวจข้อมูลใน MongoDB

จาก `D:\SE\project` เปิด shell ของ MongoDB:

```powershell
docker compose exec mongodb mongosh
```

จากนั้นพิมพ์ใน `mongosh`:

```javascript
show dbs
use project_db
show collections
db.items.find()
```

ฐานข้อมูล `project_db` และ collection `items` จะปรากฏเมื่อมีข้อมูลถูกบันทึกครั้งแรก การเปิดหน้าเว็บอย่างเดียวไม่ได้สร้างข้อมูลใน collection นี้ หากต้องการทดสอบการบันทึก API ตัวอย่าง:

```powershell
$body = @{ name = 'รายการทดสอบ'; description = 'ทดลองบันทึก MongoDB' } | ConvertTo-Json
Invoke-RestMethod -Uri http://localhost:8080/api/items -Method Post -ContentType 'application/json' -Body $body
```

กลับไปพิมพ์ `db.items.find()` ใน `mongosh` จะเห็นรายการที่เพิ่ม

## หยุดการทำงานและแก้การเชื่อมต่อ

- หยุด Frontend หรือ Backend: กด `Ctrl+C` ใน Terminal ของส่วนนั้น
- หยุด MongoDB: ที่ `D:\SE\project` ใช้ `docker compose down` (ข้อมูลใน volume ยังอยู่)
- เปลี่ยน MongoDB URI: ตั้งค่า `$env:MONGODB_URI` ในหน้าต่าง Backend ก่อนรัน Maven หรือแก้ค่าเริ่มต้นใน `backend/src/main/resources/application.properties`
- ตรวจ Frontend: ที่ `frontend/` ใช้ `npm.cmd run build`

ตัวอย่างการตั้ง URI ใน PowerShell:

```powershell
$env:MONGODB_URI = 'mongodb://localhost:27017/project_db'
mvn spring-boot:run
```

อย่าเก็บ URI ที่มีชื่อผู้ใช้และรหัสผ่านลงใน Git
