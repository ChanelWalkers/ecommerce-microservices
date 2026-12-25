# E-commerce Microservices — kiến trúc và ngữ cảnh mock interview

> Tài liệu được tổng hợp từ mã nguồn trong repo ngày 24/12/2026. Đây là kết quả đọc mã nguồn và cấu hình, **chưa phải kết quả kiểm thử end-to-end**. Dùng tài liệu này để luyện phỏng vấn Junior Java Developer; không trình bày các phần dự kiến như tính năng đã hoàn thành.

## 1. Tóm tắt 30 giây

Đây là project cá nhân mô phỏng backend thương mại điện tử bằng Java 21 và Spring Boot. Hệ thống tách các chức năng xác thực, sản phẩm và đơn hàng thành service riêng, đi qua API Gateway và dùng Eureka để tìm service. Order Service tạo đơn và phát `order_created` qua Transactional Outbox + Debezium + Kafka; Product Service nhận event để giữ tồn kho và phát `product_locked`. Code cũng có nhánh nhận sự kiện thanh toán thành công/thất bại để xác nhận đơn hoặc hoàn kho/hủy đơn. **Repo chưa có Payment Service**, nên chưa thể chứng minh một giao dịch mua hàng hoàn chỉnh từ đầu đến cuối.

## 2. Phạm vi đã triển khai

| Thành phần | Trách nhiệm trong code | Công nghệ/cách giao tiếp |
| --- | --- | --- |
| API Gateway | Định tuyến `/v1/orders/**`, `/v1/products/**`, `/v1/auth/**`, `/v1/users/**`; xác thực JWT và kiểm tra role ở gateway | Spring Cloud Gateway, Spring Security, Keycloak JWT |
| Discovery Server | Đăng ký và tìm địa chỉ service | Eureka |
| Auth Service | Đăng ký người dùng, đăng nhập, refresh token, logout, gửi email đặt lại mật khẩu qua Keycloak | Spring Boot, Keycloak Admin Client/REST API |
| Order Service | Tạo và đọc đơn; lưu đơn cùng outbox event; chuyển trạng thái đơn theo event | Spring MVC, JPA/MySQL, WebClient, Kafka |
| Product Service | Tạo/tìm sản phẩm; kiểm tra và trừ tồn kho; lưu outbox event; hoàn kho sau `payment_failed` | Spring MVC, JPA/MySQL, Kafka, Redis/Redisson, Caffeine |
| Hạ tầng local | Chạy MySQL, Redis, Kafka, Debezium Connect, Keycloak và ELK | Docker Compose trong `order-service/` |

Không có `payment-service`, Saga Orchestrator hoặc cơ sở dữ liệu Saga trong repo. Các sơ đồ trong `diagrams/` mô tả cả trạng thái **dự kiến**, không phải toàn bộ chức năng đã được triển khai.

## 3. Ranh giới dữ liệu và giao tiếp

- Order Service lưu `Order`, `OrderItem`, `OutboxEvent` trong `order_db`. Product Service lưu `Product`, `Category`, `OutboxEvent` trong `product_db`.
- Khi tạo đơn, Order Service gọi đồng bộ `POST /v1/products/search` bằng WebClient để lấy thông tin sản phẩm. Lời gọi này phụ thuộc Product Service đang hoạt động.
- Sau khi lưu đơn, các bước giữ kho và cập nhật trạng thái được nối bằng Kafka event. Cấu hình Debezium của Order/Product đọc bảng `outbox_event` và định tuyến theo `event_type` sang topic cùng tên.
- Redis được dùng cho Redisson lock và snapshot giữ kho theo `orderId`; Caffeine cache kết quả tìm sản phẩm trong thời gian 10 giây. Snapshot Redis **không nằm trong giao dịch MySQL**.
- Gateway kiểm tra JWT của Keycloak. Việc gọi thẳng các cổng service cần được xem xét riêng; không nên mặc định Gateway bảo vệ được mọi đường truy cập.

## 4. Luồng tạo đơn đang có trong code

1. Client gọi `POST /v1/orders`. Request chứa `customerId` và danh sách sản phẩm; DTO yêu cầu danh sách không rỗng và số lượng mỗi dòng ít nhất là 1.
2. Order Service gộp các dòng trùng `productId`, gọi Product Service lấy sản phẩm, kiểm tra sản phẩm tồn tại và tồn kho được trả về. Giá được lấy từ Product Service, không lấy từ client.
3. Order Service lưu `Order` trạng thái `NEW`, các `OrderItem` và `order_created` outbox event trong cùng giao dịch MySQL. API trả `201 Created` với trạng thái `NEW`; đây **chưa phải** xác nhận đặt hàng thành công.
4. Nếu connector Debezium đã được đăng ký và hoạt động, event trong outbox được đưa lên topic `order_created`. Product Service nhận event, thử lấy Redisson lock, đọc lại tồn kho từ DB, trừ kho, lưu `product_locked` outbox event và ghi snapshot giữ kho vào Redis.
5. Khi `product_locked` được phát và Order Service nhận được, đơn chuyển `NEW → PENDING`.
6. Nếu một hệ thống bên ngoài phát `payment_completed`, Order Service chuyển `PENDING → CONFIRMED` và lưu `order_confirmed` vào outbox trong cùng giao dịch DB.
7. Nếu một hệ thống bên ngoài phát `payment_failed`, Product Service đọc snapshot trong Redis, cộng trả tồn kho trong giao dịch MySQL, đánh dấu snapshot `RELEASED`, rồi gửi trực tiếp `stock_released` lên Kafka. Order Service nhận event này, chuyển `PENDING → CANCELLED`, rồi gửi trực tiếp `order_cancelled`.

| Trạng thái đơn | Event/điều kiện | Trạng thái tiếp theo | Tình trạng trong code |
| --- | --- | --- | --- |
| Chưa có đơn | `POST /v1/orders` hợp lệ | `NEW` | Đã triển khai |
| `NEW` | `product_locked` | `PENDING` | Đã triển khai |
| `PENDING` | `payment_completed` | `CONFIRMED` | Có consumer, chưa có Payment Service phát event |
| `PENDING` | `stock_released` | `CANCELLED` | Có consumer và nhánh hoàn kho sau `payment_failed` |
| `NEW` | Giữ kho thất bại | Hủy/thất bại | Chưa thấy luồng chuyển trạng thái tương ứng |

Các chuyển trạng thái trong Order Service có kiểm tra trạng thái hiện tại, nhưng chưa có một state machine chung xử lý đầy đủ mọi tình huống event đến sai thứ tự, lặp lại hoặc bị mất.

## 5. Bài toán thực tế và cách project tiếp cận

| Bài toán | Cách tiếp cận đã có | Kết quả có thể nói khi phỏng vấn | Giới hạn cần nói rõ |
| --- | --- | --- | --- |
| Một service ôm quá nhiều trách nhiệm | Tách Auth, Order, Product; Gateway + Eureka kết nối | Có ranh giới chức năng và DB riêng cho Order/Product | Chưa có triển khai/deployment đầy đủ cho toàn bộ service trong Compose |
| Client tự gửi giá hoặc gửi trùng một sản phẩm | Order Service lấy giá từ Product Service và gộp số lượng theo `productId` | Giá/số lượng được tính ở backend trước khi lưu đơn | Chưa xử lý tràn số khi tính tiền; dùng `Integer` cho tiền |
| Lưu đơn thành công nhưng phát event thất bại | Lưu `Order` và `OutboxEvent` trong cùng giao dịch; Debezium đọc outbox | Giảm rủi ro dual-write giữa DB và Kafka tại bước tạo đơn | Cần kiểm chứng connector, delivery lại và xử lý event trùng bằng test tích hợp |
| Nhiều đơn cùng tranh tồn kho | Product Service dùng Redisson lock và kiểm tra tồn kho ngay trước khi trừ | Đã thử áp dụng cơ chế đồng bộ và kiểm tra ở thời điểm cập nhật | **Chưa bảo đảm chống overselling/race condition** với cách đặt khóa hiện tại |
| Thanh toán thất bại sau khi trừ kho | Lưu snapshot giữ kho theo đơn, nghe `payment_failed`, cộng trả kho và phát `stock_released` | Có nhánh bù trừ nghiệp vụ ở Product/Order Service | Chưa có Payment Service; MySQL và Redis không cập nhật nguyên tử; chưa chứng minh hoàn kho đúng một lần |
| Truy cập API và quan sát lỗi | Gateway kiểm tra JWT/role; Order Service gửi log tới Logstash | Có lớp bảo vệ ở gateway và cấu hình log tập trung cho Order Service | Chưa chứng minh bảo vệ khi gọi trực tiếp các service; log tập trung chưa phủ mọi service |
| Tải đọc sản phẩm lặp lại | Cache Caffeine cho tìm kiếm/get theo ID | Giảm số lần đọc DB khi cache hit | Cache tìm kiếm có thể chứa tồn kho cũ trong tối đa 10 giây; chưa có cơ chế eviction khi kho đổi |

## 6. Những điểm cần trả lời trung thực khi bị hỏi sâu

### Redis lock và race condition

`ProductServiceImpl.lock()` tạo một lock key từ **toàn bộ danh sách ID sản phẩm đã sắp xếp**. Hai đơn cùng mua sản phẩm A nhưng một đơn mua thêm B sẽ có hai key khác nhau, nên vẫn có thể cập nhật A đồng thời. Lock có lease 5 giây; vì `@Transactional` nằm ở phương thức ngoài, `unlock()` trong `finally` có thể chạy trước lúc DB commit. Chưa có pessimistic lock, optimistic version hoặc câu lệnh cập nhật tồn kho có điều kiện ở DB. Vì vậy chỉ nên nói **“áp dụng Redisson lock và kiểm tra lại tồn kho để xử lý cạnh tranh”**, không nói **“đã loại bỏ race condition”** hay **“đảm bảo không oversell”**.

### Idempotency và event bị gửi lại

Kafka/Debezium có thể giao event nhiều lần. Code hiện có `eventId` trong payload nhưng chưa thấy bảng/cơ chế ghi nhận event đã xử lý. Nhận lại `order_created` có thể trừ kho thêm lần nữa. Nhánh hoàn kho kiểm tra snapshot `RESERVED/RELEASED`, nhưng việc cập nhật MySQL và Redis tách rời nên lỗi ở giữa vẫn có thể gây hoàn kho lặp. Đây là hướng cải thiện cần ưu tiên, **không phải tính năng đã hoàn tất**.

### Giao dịch và tính nhất quán

Outbox đang bao phủ tạo đơn, xác nhận đơn và giữ kho. Nhánh `cancelOrder()` gửi Kafka sau giao dịch DB; nhánh `releaseStock()` cũng gửi Kafka trực tiếp sau khi cập nhật DB/Redis. Hai nhánh này vẫn có cửa sổ “DB đã đổi nhưng event chưa gửi”. Kiểm tra tồn kho đồng bộ lúc tạo đơn chỉ là kiểm tra ban đầu; tồn kho thực phải được quyết định ở Product Service lúc giữ kho.

### Thanh toán và Saga

Repo **không có Payment Service**, không có Saga Orchestrator. Có các consumer cho `payment_completed` và `payment_failed`, cùng các sơ đồ Saga Choreography/Orchestration. Có thể giải thích đây là **luồng choreography đang được xây dựng từng phần**, không nên nhận là đã hoàn thiện Saga end-to-end. Không thấy nhánh xử lý giữ kho thất bại để hủy đơn còn `NEW`.

### Bảo mật, kiểm thử và khả năng chạy lại

- `customerId` lấy từ request tạo đơn, chưa ràng buộc với danh tính trong JWT; người dùng có thể gửi ID khác nếu không có kiểm soát bổ sung.
- Gateway cho role `USER` truy cập mọi endpoint `/v1/products/**`, bao gồm tạo sản phẩm và endpoint lock. Quyền theo từng hành động chưa được tách rõ.
- Repo đang theo dõi cấu hình chứa credential/secret. Cần chuyển sang biến môi trường hoặc secret manager và thay các giá trị đã lộ trước khi public repo.
- Các test hiện có chỉ là `contextLoads`; chưa có test nghiệp vụ, cạnh tranh tồn kho, event trùng, broker lỗi hay nhánh hoàn kho.
- Compose chủ yếu dựng hạ tầng; cấu hình ứng dụng trỏ MySQL ở `localhost:3306` với `order_db`/`product_db`, trong khi MySQL Compose mở cổng host `3308` và không tạo sẵn hai DB này. Chưa có một quy trình chạy lại toàn hệ thống được xác nhận từ repo.

## 7. Cách kể project trong phỏng vấn

**Mở đầu:** “Em xây dựng backend thương mại điện tử để học cách phối hợp nghiệp vụ đơn hàng và tồn kho giữa các service. Phần em tập trung nhất là tạo đơn, truyền event đáng tin cậy bằng outbox và xử lý giữ/hoàn tồn kho.”

**Giải thích một quyết định thiết kế:** “Em lưu đơn và `order_created` trong cùng transaction MySQL. Debezium đọc outbox và phát event, để tránh trường hợp lưu đơn thành công nhưng ứng dụng chết trước khi gọi Kafka.”

**Khi bị hỏi về kết quả:** “Code đã có luồng và cấu hình tương ứng, nhưng em chưa có test tích hợp chứng minh chống overselling hoặc idempotency. Em đã xác định những điểm cần sửa: phạm vi lock, ranh giới transaction, deduplication theo event và bù trừ khi giữ kho thất bại.”

Tránh dùng số liệu hiệu năng, tỷ lệ giảm lỗi hoặc cam kết “production-ready” nếu chưa đo và kiểm thử được.

## 8. Câu hỏi mock interview nên luyện

1. Tại sao tạo đơn trả `NEW` thay vì `CONFIRMED`? Client biết kết quả cuối bằng cách nào?
2. Tại sao Order Service vừa kiểm tra tồn kho qua HTTP, Product Service lại kiểm tra lần nữa khi nhận Kafka event?
3. Transactional Outbox giải quyết dual-write ở những bước nào? Những bước nào trong repo vẫn gửi Kafka trực tiếp?
4. Nếu Debezium phát lại `order_created`, Product Service sẽ làm gì? Làm sao chứng minh tồn kho không bị trừ hai lần?
5. Hai đơn mua các tập sản phẩm giao nhau có dùng cùng Redis lock không? Điều gì xảy ra nếu lease hết trước khi DB commit?
6. Nếu MySQL đã cộng trả kho nhưng Redis chưa đổi snapshot sang `RELEASED`, lần retry tiếp theo sẽ ra sao?
7. Nếu `payment_completed` đến trước `product_locked`, trạng thái đơn cuối cùng sẽ là gì?
8. Vì sao cache tồn kho có thể làm API tạo đơn từ chối nhầm một đơn hàng? Quyết định giữ kho thực sự nằm ở đâu?
9. Người dùng có thể tạo đơn cho `customerId` khác hoặc gọi thẳng Product Service không? Bạn sẽ chỉnh quyền và danh tính thế nào?
10. Bạn sẽ viết những test tích hợp nào để chứng minh happy path, compensation, event trùng và mất kết nối Kafka?

## 9. Prompt dùng với ChatGPT Mock Interview

> Bạn là interviewer cho vị trí Junior Java Developer. Hãy dùng tài liệu này làm nguồn sự thật duy nhất về project của tôi. Hỏi từng câu một bằng tiếng Việt, ưu tiên Java/Spring Boot, transaction, Kafka, Redis lock, idempotency, security và trade-off kiến trúc. Sau mỗi câu trả lời của tôi, hãy nhận xét ngắn gọn: phần đúng, điểm thiếu hoặc sai, một câu trả lời tốt hơn ở mức Junior và một câu hỏi đào sâu tiếp theo. Phân biệt rõ code đã có, cấu hình mới có, và phần chỉ nằm trong sơ đồ. Nếu tôi khẳng định project đã chống overselling, hoàn thiện Payment Service hoặc đảm bảo exactly-once, hãy yêu cầu tôi chứng minh bằng code/test. Đừng tự bịa kết quả benchmark hoặc tính năng chưa triển khai.

## 10. Điểm tựa trong repo để đối chiếu

- Gateway và quyền truy cập: [`api_gateway/src/main/java/com/tiendat/api_gateway/config/SecurityConfig.java`](../api_gateway/src/main/java/com/tiendat/api_gateway/config/SecurityConfig.java), [`api_gateway/src/main/resources/application.yml`](../api_gateway/src/main/resources/application.yml)
- Auth/Keycloak: [`auth-service/src/main/java/com/tiendat/auth_service/service/impl/AuthServiceImpl.java`](../auth-service/src/main/java/com/tiendat/auth_service/service/impl/AuthServiceImpl.java), [`UserServiceImpl.java`](../auth-service/src/main/java/com/tiendat/auth_service/service/impl/UserServiceImpl.java)
- Tạo đơn và trạng thái: [`OrderServiceImpl.java`](../order-service/src/main/java/com/tiendat/orderservice/service/impl/OrderServiceImpl.java), [`OrderController.java`](../order-service/src/main/java/com/tiendat/orderservice/controller/OrderController.java)
- Giữ/hoàn tồn kho: [`ProductServiceImpl.java`](../product-service/src/main/java/com/tiendat/productservice/service/impl/ProductServiceImpl.java), [`OrderCreatedConsumer.java`](../product-service/src/main/java/com/tiendat/productservice/consumer/OrderCreatedConsumer.java), [`PaymentFailedConsumer.java`](../product-service/src/main/java/com/tiendat/productservice/consumer/PaymentFailedConsumer.java)
- Outbox/CDC: [`order-outbox-connector.json`](../order-service/debezium/order-outbox-connector.json), [`product-outbox-connector.json`](../product-service/debezium/product-outbox-connector.json)
- Hạ tầng và sơ đồ: [`docker-compose.yml`](../order-service/docker-compose.yml), [`diagrams/`](../diagrams/)
