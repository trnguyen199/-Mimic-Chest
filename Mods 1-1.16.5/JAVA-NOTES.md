# MonsterChest — các bản Fabric và Java

Toàn bộ các bản dưới đây dùng **Fabric**. Chọn đúng JAR và Fabric API theo phiên bản Minecraft.
Trong cùng một phiên bản Minecraft, các Java được hỗ trợ dùng chung một file JAR.

| Minecraft | Java chạy game đã xác nhận | Fabric API | Fabric Loader |
|---|---|---|---|
| **1.16.5** | **8, 17, 21** — mỗi Java đạt 18/18 test server và test client | 0.42.0+1.16 | 0.16.5 trở lên |
| **1.19.2** | **17, 21** — mỗi Java đạt 18/18 test server và test client | 0.77.0+1.19.2 | 0.16.5 trở lên |
| **1.21.1** | **21** — bản gốc yêu cầu Java 21, log có test server và client đạt | 0.105.0+1.21.1 | 0.16.5 trở lên |

## File và thư mục

- 1.16.5: `E:\MinecraftProjects\Mods 1-1.16.5\build\libs\monster-chest-1.16.5-1.3.1.jar`.
- 1.19.2: `E:\MinecraftProjects\Mods 1-1.19.2\build\libs\monster-chest-1.19.2-1.3.1.jar`.
- 1.21.1: `E:\MinecraftProjects\Mods 1\build\libs\monster-chest-1.3.1.jar`.

Chỉ cài JAR của đúng phiên bản Minecraft vào thư mục `mods`, cùng Fabric API tương ứng.
File `-sources.jar` là mã nguồn, không phải file cài.

## Chi tiết bản 1.16.5

Đã chạy thật bằng **Java 8u451**, **Java 17.0.8** và **Java 21.0.7** trên Windows 11.
Mỗi Java đều kiểm tra săn đuổi, nhảy, bán kính 10 block, cắn 40% máu, Độc II,
lưu/tải, quay về rương, model/texture/animation và các lệnh `/give`, `/summon`.

JAR dùng bytecode Java 8 (major version 52); không cần đổi hoặc build JAR riêng khi đổi
giữa Java 8, 17 và 21. Kết quả và ảnh từng Java nằm trong `build/verification`.
Java 21 có cảnh báo JNI của LWJGL khi khởi động; lượt test vẫn hoàn tất thành công.

Java trong bảng dùng để **chạy Minecraft**. Nếu build mã nguồn bằng Gradle Wrapper 8.10.2,
dùng **JDK 17 hoặc 21**; việc build bản 1.16.5 vẫn xuất JAR tương thích Java 8.

## Bản 1.20.1 đã có sẵn

Thư mục `E:\MinecraftProjects\Mods 1-1.20.1` cũng là Fabric, khai báo Java **17 trở lên**,
Fabric Loader **0.16.10 trở lên**, Fabric API **0.92.12+1.20.1**. Java 17 phù hợp với mức
bytecode của bản này. Log đã có xác nhận **15/15 test server trên Java 21**; chưa xác nhận
lại test client của bản 1.20.1 trong đợt này. Không gộp kết quả đó với các bản đã kiểm thử đầy đủ ở bảng trên.
