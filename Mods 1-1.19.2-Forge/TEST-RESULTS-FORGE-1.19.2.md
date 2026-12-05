# Monster Chest 1.3.1 — kiểm thử Forge 1.19.2

Ngày kiểm thử: **15/11/2026**, giờ Việt Nam.

## Môi trường và file cài

- Minecraft **1.19.2**, Forge **43.5.0**, Windows 11.
- Microsoft OpenJDK **17.0.8, 64-bit**; Gradle **8.10.2**, ForgeGradle **6.0.54**.
- File cài: `monster-chest-forge-1.19.2-1.3.1.jar`, cũng có tại `build/libs`.
- SHA-256: `6bb72335ddd3bd48fb0657ef1c461f1070b88209a2cae09bf475caee7ff7ef5e`.

## Build và server: đạt 18/18

Đã chạy `gradlew.bat build runGameTestServer` với kết quả `BUILD SUCCESSFUL`.
Server Minecraft thật báo `All 18 required tests passed`.

Các bài test kiểm tra:

- Kích hoạt rương bằng nhấn mở, nhớ vị trí/hướng gốc, giữ 24 máu và khả năng tồn tại.
- Đánh thức nhóm trong bán kính 10 block theo ba chiều, không lan tiếp ra ngoài; giữ nguyên rương thường và đồ bên trong.
- Khóa người kích hoạt, bắt đầu tìm đường ngay, đổi đường theo mục tiêu và đi qua hành lang một block.
- Đuổi/nhảy, lấy đà rồi cắn ở thời điểm hàm khép; có thể né khỏi tầm trước lúc trúng đòn.
- Cắn đúng 40% máu tối đa trên Easy/Normal/Hard; xuyên giáp Netherite, Bảo vệ IV, Kháng cự V và thời gian miễn sát thương.
- Độc II trong 200 tick, tiếp tục gây sát thương sau khi thoát; máu hấp thụ và vật tổ vẫn hoạt động.
- Không gây sát thương người Sáng tạo hoặc Khán giả.
- Lưu/tải máu, vị trí, hướng rương và trạng thái quay về.
- Mất mục tiêu hoặc giết người chơi thì quay về và đóng lại; có thể kích hoạt lại.
- Chờ khi vị trí gốc có block khác, không ghi đè block đó.

Bằng chứng: `build/gametest-results.xml`, `tools/porting/server-flat-test.log`.

## Client, model và animation: đạt

Đã chạy `gradlew.bat runVisualTest` với kết quả `BUILD SUCCESSFUL`:

- Mở client Forge và tạo thế giới local riêng, sau kiểm tra tự đóng game.
- Nạp đủ tám phần model Mimic; các model không dùng texture thiếu.
- Chạy thật `/give @s monster_chest:monster_chest` và `/summon monster_chest:mimic`.
- Kích hoạt rương và xác nhận animation cắn được truyền từ server sang client qua cơ chế spawn/network của Forge.
- Log có `MIMIC COMMAND TESTS PASSED` và `MIMIC VISUAL TEST PASSED`.
- Lưu 33 ảnh; đã xem trực tiếp ảnh rương đóng, Mimic mở và khung hình cắn.

Ảnh: `build/visualtest/captures/before.png`, `after.png`, `frame-130.png` đến `frame-190.png`.
Log: `tools/porting/client-test.log`, `build/visualtest/logs/latest.log`.

## Kiểm tra gói phát hành và bản gốc

- JAR có metadata Forge `META-INF/mods.toml`, không có metadata hoặc mã phụ thuộc Fabric.
- Bytecode của cả 11 class có major version **61**, tương ứng Java **17**.
- JAR đã được `reobfJar` xử lý; không đóng gói mã test server/client.
- CRC của ZIP và JSON tài nguyên hợp lệ; bản tại thư mục gốc trùng bản `build/libs`.
- 28 file nguồn/tài nguyên Fabric gốc không thay đổi; 15 file assets trong bản Forge giữ nguyên nội dung.
- Manifest đối chiếu: `original-fabric-source-sha256.json`.
- Kết quả máy đọc: `build/verification/package-verification.json`.

## Java và phạm vi kiểm thử

Dùng **Java 17 64-bit** để chơi; dùng **JDK 17** khi sửa mã/build.
Đây cũng là phiên bản theo [tài liệu Forge 1.19.x](https://docs.minecraftforge.net/en/1.19.x/gettingstarted/).
Máy hiện tại có Java 17 trong runtime `java-runtime-gamma`; đường dẫn launcher có trong `README.md`.

Đã kiểm thử server GameTest và client với integrated server local. Chưa kiểm thử phiên nhiều người qua mạng
hoặc Java 21 cho bản Forge này. Kết quả Java 21 của bản Fabric không áp dụng cho bản Forge.
