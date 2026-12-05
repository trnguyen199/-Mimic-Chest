# Monster Chest 1.3.1 — kết quả kiểm thử Fabric 1.16.5

Ngày: 15/11/2026, giờ Việt Nam.

## Kết quả cuối cùng

| Java chạy Minecraft | Server | Client, model, animation và lệnh |
|---|---|---|
| Java 8u451 | 18/18 đạt | Đạt |
| Java 17.0.8 | 18/18 đạt | Đạt |
| Java 21.0.7 | 18/18 đạt | Đạt |

Ba lượt dùng cùng mã mod và cùng JAR tương thích Java 8.

## Gói phát hành

- Minecraft 1.16.5; Fabric Loader 0.16.5; Fabric API 0.42.0+1.16.
- File `build/libs/monster-chest-1.16.5-1.3.1.jar`, có bản sao ngay trong thư mục dự án.
- Bytecode Java 8, major version 52; không đóng gói mã thử server/client vào JAR.
- SHA-256: `2ec8434a900520206dfe2559e37798c73628056bebca8bd2e7d415c104d0b810`.
- Giữ ID `monster_chest`, item/block `monster_chest:monster_chest` và entity `monster_chest:mimic`.
- Đối chiếu SHA-256 xác nhận 35 file nguồn 1.19.2 được giữ nguyên tại thư mục cũ.

## Nội dung kiểm tra

18 bài kiểm tra chạy với entity và AI thật trong server Minecraft 1.16.5:

- Kích hoạt bằng mở rương, khóa người kích hoạt và bắt đầu tìm đường ngay.
- Bán kính đánh thức chính xác 10 block trong ba chiều, không lan tiếp; giữ rương thường và đồ bên trong.
- Bám mục tiêu khi đổi hướng, đi qua hành lang một block, đuổi và nhảy.
- Cắn có lấy đà, sát thương đúng lúc hàm khép; né khỏi tầm thì không trúng.
- Cắn đúng 40% máu tối đa, xuyên giáp/Bảo vệ/Kháng cự và thời gian miễn sát thương.
- Sát thương không đổi theo độ khó; Độc II 200 tick tiếp tục sau khi người chơi thoát.
- Giữ máu hấp thụ, vật tổ và miễn sát thương của Sáng tạo/Khán giả.
- Lưu/tải trạng thái, máu, vị trí, hướng và quá trình quay về.
- Giết mục tiêu hoặc mất mục tiêu thì quay về; đóng thành rương và có thể kích hoạt lại.
- Không ghi đè block chiếm vị trí gốc.

Client tạo thế giới thử riêng, kiểm tra đủ 8 model, texture rương, chuyển thành Mimic,
đồng bộ animation cắn; chạy thật `/give @s monster_chest:monster_chest` và
`/summon monster_chest:mimic 6 64 6 {NoAI:1b}`. Đã xem ảnh rương đóng, mở và khung hình cắn.

Bộ test được chuyển sang runner riêng cho API 1.16.5, có kiểm tra kết quả trong Gradle;
không chỉ dựa vào việc tiến trình Minecraft trả về mã thoát 0.

## Bằng chứng

Kết quả từng Java lưu riêng tại `build/verification/java8`, `java17`, `java21`:
XML 18 bài test, log server, log client, ảnh chụp và `summary.json`.

Phạm vi: dedicated server thử và client có integrated server trên Windows 11.
Chưa chạy phiên nhiều người qua mạng hoặc modpack bên ngoài.

## Chạy lại

Gradle dùng JDK 17 hoặc 21. Chọn Java chạy Minecraft bằng tham số riêng:

```powershell
.\gradlew.bat build
.\gradlew.bat runGameTest runVisualTest "-PminecraftJavaHome=C:\Java\jre8"
python tools/archive_verification.py java8
```

Thay đường dẫn và nhãn `java8` bằng Java muốn kiểm tra.
