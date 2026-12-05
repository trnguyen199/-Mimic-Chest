# Monster Chest 1.3.1 — kiểm thử Minecraft 1.19.2

Ngày kiểm thử: 15/11/2026 (giờ Việt Nam).

## Môi trường

- Minecraft 1.19.2, Fabric Loader 0.16.5, Fabric API 0.77.0+1.19.2.
- Java 17.0.8, Gradle 8.10.2, Windows 11.
- Kiểm thử bổ sung bằng Java 21.0.7: cùng Minecraft, Loader, Fabric API và mã mod.
- Mã nguồn sao chép từ `E:\MinecraftProjects\Mods 1` sang thư mục riêng.

## Server GameTest: 18/18 đạt

Đã chạy server Minecraft thật qua `gradlew.bat runGameTest`, kiểm tra:

- Nhấn mở mới đánh thức rương; giữ 24 máu và trạng thái tồn tại.
- Đánh thức rương trong bán kính 10 block theo cả ba chiều, không lan tiếp và không tác động rương thường hoặc đồ bên trong.
- Khóa người kích hoạt, tìm đường ngay, theo khi đổi hướng và đi qua hành lang một block.
- Đuổi và nhảy; cắn sau khi lấy đà, chỉ gây sát thương khi hàm khép; có thể né khỏi tầm.
- Cắn đúng 40% máu tối đa, xuyên giáp Netherite/Bảo vệ IV/Kháng cự V và thời gian miễn sát thương.
- Sát thương giữ nguyên ở Easy/Normal/Hard, áp dụng Độc II trong 200 tick; độc tiếp tục sau khi thoát.
- Giữ cơ chế máu hấp thụ và vật tổ; không gây sát thương người Sáng tạo hoặc Khán giả.
- Lưu/tải máu, vị trí gốc và hướng rương.
- Mất mục tiêu hoặc giết người chơi thì quay về, đóng rương và có thể kích hoạt lại.
- Chờ khi vị trí gốc có block khác, không ghi đè block đó.

Báo cáo máy đọc: `build/gametest-results.xml`.

## Client và lệnh: đạt

Đã mở Minecraft 1.19.2, tạo thế giới thử riêng, kiểm tra và tự đóng game:

- Đủ 8 phần model, không dùng texture thiếu; đã xem ảnh rương đóng, Mimic mở và khung hình cắn.
- Rương biến thành Mimic và animation cắn đồng bộ từ server sang client.
- Chạy thật `/give @s monster_chest:monster_chest`: nhận đúng item.
- Chạy thật `/summon monster_chest:mimic 6 64 6 {NoAI:1b}`: tạo đúng entity.
- Log có cả `MIMIC COMMAND TESTS PASSED` và `MIMIC VISUAL TEST PASSED`.
- Lệnh build và hai lượt test kết thúc với `BUILD SUCCESSFUL`.

Ảnh kiểm tra: `build/visualtest/captures/before.png`, `after.png` và 31 khung hình animation.
Log: `build/visualtest/logs/latest.log`.

## Kiểm tra gói phát hành

- ID mod: `monster_chest`; block/item: `monster_chest:monster_chest`; entity: `monster_chest:mimic`.
- JAR dùng bytecode Java 17 (major version 61).
- Không đóng gói mã GameTest hoặc mã thử client vào JAR phát hành.
- JSON tài nguyên hợp lệ; kèm texture rương để tương thích atlas của 1.19.2.
- Đối chiếu SHA-256 xác nhận các file nguồn gốc không bị sửa; manifest tại `original-source-sha256.json`.

File cài: `monster-chest-1.19.2-1.3.1.jar` ngay trong thư mục dự án, trùng bản tại `build/libs`.

SHA-256: `de3cb15d38047e151181111f6a945eb0d6a1ee8a7e5a9a29b70d6f75ea1a49cb`.

## Kiểm thử bổ sung Java 21: đạt

Chạy `gradlew.bat runGameTest runVisualTest --offline` với Microsoft JDK 21.0.7:

- Server báo `java 21`, Minecraft 1.19.2; đạt 18/18 bài GameTest.
- Client báo `java 21`; vào thế giới thử, nạp đủ 8 model và texture.
- `/give`, `/summon`, chuyển rương thành Mimic và animation cắn đều đạt.
- Kết thúc với `BUILD SUCCESSFUL`; không cần thay file JAR đã giao.
- Có cảnh báo JNI của LWJGL khi khởi động Java 21; lượt test vẫn hoàn tất thành công.

Bằng chứng được lưu riêng tại `build/verification/java17` và `build/verification/java21`.
[Fabric khuyến nghị Java 17 cho Minecraft 1.17–1.20.4](https://wiki.fabricmc.net/player:tutorials:java:windows);
Java 21 đã được xác nhận chạy được với bản mod và môi trường thử trên.

## Chạy lại

Đặt `JAVA_HOME` trỏ tới JDK 17, sau đó trong thư mục dự án:

```powershell
.\gradlew.bat build runGameTest runVisualTest
```

Phạm vi kiểm thử: server GameTest và client với thế giới local; chưa chạy phiên nhiều người qua mạng.
