# Monster Chest — Forge 1.19.2

Bản sao độc lập từ `E:\MinecraftProjects\Mods 1-1.19.2` (Fabric). Bản gốc được giữ nguyên.

## Cài đặt

- Minecraft **1.19.2**, Minecraft Forge **43.5.0 trở lên trong nhánh 43.x**.
- Dùng **Java 17 64-bit**. Nếu sửa mã hoặc build, dùng **JDK 17**.
- Chép `monster-chest-forge-1.19.2-1.3.1.jar` vào thư mục `mods` của profile Forge.
- Gỡ bản Monster Chest Fabric hoặc bản Monster Chest cũ khỏi profile đó để tránh trùng ID.
- Bản Forge này chạy độc lập, không cần Fabric API hoặc thư viện mod bổ sung.
- Chơi nhiều người: cài cùng bản mod trên cả máy chủ và máy người chơi.

Máy hiện tại có Java 17 tại:

```text
C:\Users\Lenovo\AppData\Roaming\.minecraft\runtime\java-runtime-gamma\windows\java-runtime-gamma\bin\javaw.exe
```

Chọn đường dẫn này trong mục Java executable của launcher nếu launcher đang dùng Java khác.
Theo [tài liệu Forge 1.19.x](https://docs.minecraftforge.net/en/1.19.x/gettingstarted/), phiên bản Java chuẩn là 17.

## Chơi thử

```mcfunction
/give @p monster_chest:monster_chest
/summon monster_chest:mimic
```

Đặt rương rồi nhấn chuột phải để đánh thức Mimic và các rương bẫy trong bán kính 10 block.
Mimic khóa người kích hoạt, đuổi theo, nhảy và cắn sau khi lấy đà. Cú cắn gây 40% máu tối đa,
xuyên giáp/Bảo vệ/Kháng cự và gây Độc II trong 10 giây. Máu hấp thụ và vật tổ vẫn hoạt động.
Người Sáng tạo và Khán giả không bị tấn công. Mất dấu mục tiêu trong 5 giây hoặc giết được
mục tiêu thì Mimic quay về vị trí cũ, đóng lại thành rương và có thể kích hoạt lại.
Rương thường và đồ bên trong không bị tác động; vị trí gốc có block khác sẽ được giữ nguyên.

## Build và kiểm thử

Trong PowerShell, đặt `JAVA_HOME` trỏ đến JDK 17:

```powershell
$env:JAVA_HOME = 'C:\Users\Lenovo\AppData\Roaming\.minecraft\runtime\java-runtime-gamma\windows\java-runtime-gamma'
.\gradlew.bat build
.\gradlew.bat runGameTestServer
.\gradlew.bat runVisualTest
```

Gradle Wrapper đi kèm dùng Gradle 8.10.2, ForgeGradle 6.0.54 và official mappings 1.19.2.
File cài được tạo trong `build/libs`. Mã test tại `src/gametest` chỉ chạy trong môi trường phát triển,
không nằm trong JAR phát hành. Test client tạo thế giới riêng trong `build/visualtest`, kiểm tra
model/texture, lệnh, chuyển rương và animation rồi tự đóng. Ảnh lưu trong `build/visualtest/captures`.
GameTest chạy trong `build/gametest`, xuất báo cáo `build/gametest-results.xml`.

Kết quả đã chạy thực tế được ghi trong `TEST-RESULTS-FORGE-1.19.2.md`.
