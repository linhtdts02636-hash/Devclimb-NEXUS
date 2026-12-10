package com.devclimb.e2e;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.devclimb.e2e.support.E2EConfig;
import com.devclimb.e2e.support.E2ESupport;

/**
 * HU-E2E-01: Luồng Post + Tag + Reaction + Ảnh.
 *
 * Kịch bản:
 *   1. Đăng nhập bằng tài khoản thành viên (qua UI trang /login).
 *   2. Vào cộng đồng cần test, mở modal tạo bài viết.
 *   3. Nhập tiêu đề + nội dung có "#e2etag", đính kèm 1 file ảnh.
 *   4. Đăng bài và xác nhận bài mới xuất hiện trong feed (kèm ảnh và nội dung).
 *   5. Mở trang chi tiết bài viết, xác nhận ảnh + nội dung hiển thị đúng.
 *   6. Bấm Like rồi Dislike, xác nhận số đếm thay đổi đúng.
 *   7. Tải lại trang, xác nhận trạng thái reaction được server lưu giữ nguyên.
 *
 * Cấu hình bắt buộc (biến môi trường, thiếu thì test SKIP):
 *   E2E_BASE_URL (tùy chọn, mặc định http://localhost:5173), E2E_EMAIL,
 *   E2E_PASSWORD, E2E_COMMUNITY. Tài khoản cần là thành viên có quyền đăng bài.
 *
 * Lưu ý gap so với test plan: phần "bình luận" chưa test được vì backend chưa có
 * API tạo reply cho post thường (CreatePostRequest không có trường parentId).
 */
@Test
public class PostFlowE2ETest extends E2ESupport {

	// Dữ liệu dùng xuyên suốt luồng test (tiêu đề kèm timestamp để tìm đúng bài trong feed).
	private static final String TITLE = "E2E bai viet kiem thu " + System.currentTimeMillis();
	private static final String CONTENT = "Noi dung E2E voi #e2etag va anh dinh kem.";

	// File ảnh PNG 1x1 tạm tạo lúc chạy test để đính kèm bài viết.
	private Path imageFile;

	@BeforeClass
	public void prepare() throws Exception {
		// Thiếu cấu hình thì SKIP cả class (TestNG đánh dấu skipped, không FAIL).
		E2EConfig.require("E2E_EMAIL", "E2E_PASSWORD", "E2E_COMMUNITY");

		// Giải mã chuỗi base64 tĩnh thành file PNG thật để Selenium upload được.
		byte[] png = Base64.getDecoder().decode(
				"iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==");
		imageFile = Path.of("target", "e2e-upload-" + System.currentTimeMillis() + ".png");
		Files.write(imageFile, png);
	}

	// Bước 1 + 2: đăng nhập và vào trang cộng đồng.
	/**
	 * Tiền đề: cấu hình tài khoản thành viên/cộng đồng đã hợp lệ; trình duyệt đã mở.
	 * Thao tác: đăng nhập qua UI, chờ chuyển sang /home rồi mở trang cộng đồng.
	 * Kết quả mong đợi: nút "Create post" xuất hiện sau khi cộng đồng và membership tải xong.
	 */
	public void loginThenOpenCommunity() {
		loginWithUi(E2EConfig.EMAIL, E2EConfig.PASSWORD);
		// Guard auth sẽ chuyển tới /home sau khi đăng nhập thành công.
		wait.until(webDriver -> webDriver.getCurrentUrl().contains("/home"));

		open("/community/" + E2EConfig.COMMUNITY);
		// Chờ nút "Create post" xuất hiện nghĩa là community + membership đã tải xong.
		waitForVisible(By.xpath("//button[contains(normalize-space(), 'Create post')]"));
	}

	// Bước 3 + 4: tạo bài có ảnh và #e2etag, kiểm tra hiển thị trong feed.
	/**
	 * Tiền đề: đã đăng nhập và đang ở cộng đồng có nút "Create post".
	 * Thao tác: nhập tiêu đề/nội dung, upload file PNG đã tạo trong BeforeClass, đăng bài và reload feed.
	 * Kết quả mong đợi: card bài có đúng tiêu đề, nội dung #e2etag và ít nhất một ảnh trong feed.
	 */
	public void createPostWithImageAndTag() {
		click(By.xpath("//button[contains(normalize-space(), 'Create post')]"));
		waitForVisible(By.id("post-title"));

		type(By.id("post-title"), TITLE);
		type(By.id("post-content"), CONTENT);

		// Đính kèm ảnh: gửi đường dẫn tuyệt đối vào input[type=file].
		List<WebElement> fileInputs = driver.findElements(By.cssSelector("input[type='file']"));
		Assert.assertFalse(fileInputs.isEmpty(), "Modal soạn bài phải có input đính kèm file.");
		fileInputs.get(0).sendKeys(imageFile.toAbsolutePath().toString());

		// Bấm nút Post rồi chờ modal đóng (input tiêu đề biến mất khỏi DOM).
		click(By.cssSelector("button.btn--primary"));
		wait.until(webDriver -> driver.findElements(By.id("post-title")).isEmpty());

		// Tải lại feed để chắc chắn bài mới đã lưu và hiển thị từ server.
		driver.navigate().refresh();

		String cardText = waitForVisible(cardByTitle(TITLE)).getText();
		Assert.assertTrue(cardText.contains(TITLE), "Bài vừa đăng phải xuất hiện trong feed.");
		Assert.assertTrue(cardText.contains("#e2etag"), "Nội dung bài phải hiển thị kèm #e2etag.");
		Assert.assertFalse(imagesInside(cardByTitle(TITLE)).isEmpty(),
				"Bài vừa đăng phải hiển thị ảnh đính kèm trong feed.");
	}

	// Bước 5: mở trang chi tiết bài, xác nhận ảnh + tiêu đề hiển thị đúng.
	/**
	 * Tiền đề: bài vừa tạo đã xuất hiện trong feed và có ảnh upload trong card.
	 * Thao tác: trích postId từ URL /uploads/posts/{postId}/..., mở trang chi tiết bài.
	 * Kết quả mong đợi: trang chi tiết có đúng tiêu đề và hiển thị ảnh đính kèm.
	 */
	public void openDetailAndCheckImage() {
		// Lấy postId từ URL ảnh upload (dạng /uploads/posts/{postId}/{uuid}.png).
		WebElement feedImage = waitForVisible(By.cssSelector("img.post-images__image"));
		String imageSrc = feedImage.getAttribute("src");
		Assert.assertTrue(imageSrc.contains("/uploads/posts/"),
				"Ảnh upload phải nằm dưới /uploads/posts/: " + imageSrc);
		String postId = imageSrc.replaceAll(".*uploads/posts/(\\d+)/.*", "$1");

		open("/community/" + E2EConfig.COMMUNITY + "/posts/" + postId);
		String detailText = waitForVisible(cardByTitle(TITLE)).getText();
		Assert.assertTrue(detailText.contains(TITLE), "Trang chi tiết phải hiển thị đúng tiêu đề bài viết.");
		Assert.assertFalse(driver.findElements(By.cssSelector("img.post-images__image")).isEmpty(),
				"Trang chi tiết phải hiển thị ảnh đính kèm.");
	}

	// Bước 6: bấm Like rồi Dislike, theo dõi số đếm thay đổi đúng.
	/**
	 * Tiền đề: đang ở trang chi tiết của bài TITLE và hai nút reaction đã render.
	 * Thao tác: ghi đếm ban đầu, bấm Like rồi bấm Dislike để thay thế reaction.
	 * Kết quả mong đợi: Like tăng 1 rồi quay lại, Dislike tăng 1 sau thao tác cuối.
	 */
	public void likeThenDislike() {
		By upButton = By.cssSelector(".reaction__button--up");
		By downButton = By.cssSelector(".reaction__button--down");

		int beforeUp = countOf(upButton);
		click(upButton);
		// Chờ server xác nhận rồi số đếm Like tăng thêm 1.
		wait.until(webDriver -> countOf(upButton) == beforeUp + 1);

		int beforeDown = countOf(downButton);
		click(downButton);
		// Dislike thay thế Like: đếm Like quay về giá trị cũ, Dislike tăng thêm 1.
		wait.until(webDriver -> countOf(downButton) == beforeDown + 1 && countOf(upButton) == beforeUp);
	}

	// Bước 7: tải lại trang, trạng thái reaction phải được server lưu giữ nguyên.
	/**
	 * Tiền đề: Like/Dislike vừa hoàn tất và số đếm hiện tại đã được ghi nhận.
	 * Thao tác: reload trang chi tiết và chờ card bài TITLE render lại.
	 * Kết quả mong đợi: số đếm Like và Dislike trước/sau reload không thay đổi.
	 */
	public void reloadKeepsReactionState() {
		int beforeUp = countOf(By.cssSelector(".reaction__button--up"));
		int beforeDown = countOf(By.cssSelector(".reaction__button--down"));

		driver.navigate().refresh();
		waitForVisible(cardByTitle(TITLE));

		Assert.assertEquals(countOf(By.cssSelector(".reaction__button--up")), beforeUp,
				"Số Like phải giữ nguyên sau khi tải lại trang.");
		Assert.assertEquals(countOf(By.cssSelector(".reaction__button--down")), beforeDown,
				"Số Dislike phải giữ nguyên sau khi tải lại trang.");
	}

	// ===== Các hàm tiện ích nội bộ =====

	/**
	 * Tiền đề: tiêu đề bài được render trong thẻ h2 của một article.
	 * Thao tác: ghép tiêu đề thành locator XPath chính xác.
	 * Kết quả: trả về article card chứa bài có tiêu đề title để kiểm tra feed/chi tiết.
	 */
	// Định vị card bài viết theo tiêu đề (thẻ <article> chứa <h2> tiêu đề).
	private By cardByTitle(String title) {
		return By.xpath("//article[.//h2[normalize-space()='" + title + "']]");
	}

	/**
	 * Tiền đề: locator card đã trỏ đúng đến article của bài cần kiểm tra.
	 * Thao tác: tìm phần tử ảnh post trong phạm vi card thay vì toàn trang.
	 * Kết quả: danh sách ảnh dùng để xác nhận bài có đính kèm file hay không.
	 */
	// Danh sách ảnh bên trong một card cụ thể (phân biệt với ảnh ở card khác).
	private List<WebElement> imagesInside(By cardLocator) {
		WebElement card = driver.findElement(cardLocator);
		return card.findElements(By.cssSelector("img.post-images__image"));
	}

	/**
	 * Tiền đề: nút reaction đã render, có thể có hoặc chưa có phần tử count.
	 * Thao tác: đọc text của span .reaction__count; nếu nút chưa xuất hiện thì dùng 0.
	 * Kết quả: trả về số đếm số nguyên để test so sánh trước và sau thao tác.
	 */
	// Đọc số đếm của một nút reaction; chưa render thì coi như 0.
	private int countOf(By button) {
		List<WebElement> buttons = driver.findElements(button);
		if (buttons.isEmpty()) {
			return 0;
		}
		String text = buttons.get(0).findElement(By.cssSelector(".reaction__count")).getText().trim();
		return Integer.parseInt(text);
	}
}
