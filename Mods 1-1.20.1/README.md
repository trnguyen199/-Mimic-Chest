# Monster Chest — Fabric 1.20.1

Rương bẫy trông như rương thường. Nhấn chuột phải để đánh thức nó thành Mimic:
rương quái vật có răng nanh, lưỡi tím và bốn chân, đuổi theo người chơi và nhảy qua
địa hình. Hàm cạp liên tục; đòn cắn có thời gian lấy đà và chỉ gây sát thương khi
hàm khép, nếu người chơi vẫn ở trong tầm cắn. Khi kích hoạt một rương bẫy, tất cả
rương bẫy khác trong bán kính 10 block quanh rương đó cũng thức dậy và cùng đuổi
người kích hoạt. Bán kính tính theo khoảng cách thực trong cả ba chiều; không lan
tiếp ra ngoài vùng này. Rương chứa đồ thông thường không bị biến đổi.

Mimic khóa ngay người kích hoạt làm mục tiêu, quay mặt và bắt đầu tìm đường ngay
sau khi cả nhóm rương đã mở. Nó bám mục tiêu đó, cập nhật đường đi mỗi 0,2 giây khi
người chơi đổi vị trí hoặc khi bị kẹt, đi qua được lối rộng một block, và dừng lại
để cắn khi áp sát. Không có hành vi đi lang thang khi đang săn; nhảy chỉ diễn ra
thưa hơn lúc đuổi xa để giảm xoay vòng và lao quá mục tiêu.

Mỗi Mimic nhớ vị trí và hướng đặt ban đầu. Khi giết được người chơi, hoặc không
còn thấy mục tiêu trong 5 giây, nó ngừng tấn công và đi về chỗ cũ, rồi biến lại
thành rương đóng. Có thể nhấn chuột phải để kích hoạt lại, kể cả đánh thức nhóm
rương trong bán kính 10 block. Vị trí gốc và trạng thái quay về được lưu cùng thế giới.
Nếu đường bị chặn, nó khôi phục rương ở chỗ cũ sau 10 giây; nếu ô đó đang có block
khác, nó chờ ô trống để không ghi đè block của người chơi.

Chức năng nhớ chỗ cũ áp dụng cho rương được kích hoạt bằng bản mới. Mimic đã sinh
từ bản cũ, hoặc tạo trực tiếp bằng `/summon`, không có dữ liệu rương nguồn để quay về.

## Cài đặt và chơi thử

- Dùng Minecraft **1.20.1**, Fabric Loader **0.16.10 trở lên**, Java **17 trở lên** và
  Fabric API cho **1.20.1** (dự án dùng **0.92.12+1.20.1**).
- Chép `build/libs/monster-chest-1.20.1-1.3.1.jar` vào thư mục `mods`, thay phiên bản cũ.
- Khi chơi nhiều người, cài mod cùng Fabric API trên cả server và client.
- Lấy rương bằng `/give @p monster_chest:monster_chest`.
- Đặt rương, chuyển sang Sinh tồn rồi nhấn chuột phải. Mimic không tấn công người
  chơi Sáng tạo hoặc Khán giả, giống cách mob thù địch thông thường chọn mục tiêu.
- Có thể dùng `/summon monster_chest:mimic` để tạo Mimic trực tiếp.

Mimic có 24 máu, tốc độ di chuyển cơ bản 0.54 và phạm vi tìm mục tiêu 32 block.
Đòn cắn gây sát thương bằng **40% máu tối đa**, xuyên giáp và phù phép Bảo vệ,
rồi gây **Độc II trong 10 giây**. Người đầy 20 máu còn 12 máu ngay sau cú cắn,
sau đó tiếp tục mất máu do độc. Máu hấp thụ và vật tổ hoạt động theo cơ chế
Minecraft; độc dừng ở nửa trái tim. Vẫn có thể né ra khỏi tầm trước khi hàm khép.
Người chơi Sáng tạo và Khán giả không bị đòn cắn gây sát thương.

## Phát triển

Dùng Gradle Wrapper **8.10.2** đi kèm dự án và JDK **17** hoặc **21**.
Mod được biên dịch với `--release 17`; Java **8**, **11** và **16** không chạy được bản này.
Các phiên bản Java mới hơn cần kiểm tra riêng với Minecraft, Fabric và các mod khác.

```text
.\gradlew.bat build
.\gradlew.bat runGameTest
.\gradlew.bat runVisualTest
```

`runGameTest` kiểm tra kích hoạt, lưu/tải, đuổi/nhảy, thời điểm cắn và né đòn trong
Minecraft server, cùng bán kính đánh thức, quay về và kích hoạt lại. `runVisualTest` tạo thế giới thử riêng, xác nhận model và đồng bộ
animation, lưu ảnh vào `build/visualtest/captures`, rồi tự đóng. Mã thử nghiệm trong
`src/gametest` không được đóng gói vào JAR phát hành.

`python tools/create_mimic_model.py` tạo model rương đóng và các phần model Mimic
được renderer điều khiển riêng: thân, hàm, lưỡi, gân và bốn chân.
