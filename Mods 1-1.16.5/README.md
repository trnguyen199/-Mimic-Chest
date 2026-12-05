# Monster Chest 1.3.1 — Fabric 1.16.5

Bản sao độc lập của MonsterChest, chuyển từ bản Fabric 1.19.2 về Minecraft 1.16.5.
Giữ ID mod, item, entity, model, animation, chức năng và các lệnh cũ.
Các thư mục phiên bản trước không bị thay đổi mã nguồn.

## Cài đặt

- Minecraft **1.16.5**, **Fabric Loader 0.16.5 trở lên**.
- Fabric API **0.42.0+1.16**, đúng bản dành cho Minecraft 1.16.5.
- JAR phát hành dùng bytecode Java 8. Xem các Java đã kiểm thử tại `JAVA-NOTES.md`.
- Chép `monster-chest-1.16.5-1.3.1.jar` vào `mods`; bản build cũng nằm trong `build/libs`.
- Cài mod và Fabric API trên cả client và server khi chơi nhiều người.
- File `-sources.jar` là mã nguồn, không dùng làm file cài mod.

## Lệnh và cách chơi

```text
/give @p monster_chest:monster_chest
/summon monster_chest:mimic
```

Đặt rương rồi nhấn chuột phải để đánh thức. Rương bẫy khác trong bán kính 10 block
ngay quanh rương đó cũng thức dậy; tính khoảng cách ba chiều, không lan tiếp.
Rương thường và đồ chứa bên trong rương thường được giữ nguyên.

Mimic khóa người kích hoạt, cập nhật đường đi, đi qua lối rộng một block, nhảy
và dừng để cắn khi áp sát. Có 24 máu, tốc độ cơ bản 0.54 và phạm vi tìm mục tiêu
32 block. Hàm có lấy đà; chỉ gây sát thương khi khép nếu mục tiêu còn trong tầm.

Mỗi cú cắn gây 40% máu tối đa, xuyên giáp, Bảo vệ, Kháng cự và thời gian miễn sát
thương; gây Độc II trong 10 giây. Máu hấp thụ và vật tổ vẫn hoạt động. Người Sáng
tạo và Khán giả không bị cắn. Độc không kết liễu người chơi.

Mimic nhớ vị trí và hướng rương, lưu cùng thế giới. Khi giết người chơi hoặc mất
mục tiêu 5 giây, nó quay về và đóng thành rương để có thể kích hoạt lại. Nếu đường
bị chặn, nó khôi phục tại chỗ cũ sau 10 giây; nếu có block khác chiếm chỗ, nó chờ
đến khi chỗ trống, không ghi đè. Mimic tạo bằng `/summon` không có rương nguồn để quay về.

## Build và kiểm thử

Gradle Wrapper 8.10.2 chạy bằng JDK 17 hoặc 21; JAR phát hành biên dịch ở mức Java 8.

```powershell
.\gradlew.bat build
.\gradlew.bat runGameTest runVisualTest "-PminecraftJavaHome=C:\Java\jre8"
```

Thay đường dẫn trên bằng thư mục Java muốn dùng chạy game. Nếu bỏ `minecraftJavaHome`,
game dùng Java của Gradle. `runGameTest` tạo server thử tại `build/gametest`, chạy
18 bài kiểm tra bằng entity và AI thật, ghi XML rồi tự đóng. `runVisualTest` tạo
thế giới client thử, kiểm tra model, texture, lệnh, animation, lưu ảnh và tự đóng.

Mã `src/gametest` không được đóng gói vào JAR phát hành. Bằng chứng từng Java nằm
trong `build/verification`; tóm tắt tại `TEST-RESULTS-1.16.5.md`.

`upstream-source-sha256.json` đối chiếu các file nguồn 1.19.2 ban đầu.
`python tools/create_mimic_model.py` tạo lại model rương đóng và tám phần Mimic.