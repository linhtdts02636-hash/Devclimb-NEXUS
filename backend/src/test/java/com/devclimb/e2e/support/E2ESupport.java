package com.devclimb.e2e.support;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;

/**
 * Lớp nền chung cho mọi test E2E (Selenium + TestNG).
 *
 * Trách nhiệm:
 *  - Khởi tạo ChromeDriver trước khi chạy class và đóng sau khi xong.
 *  - Cung cấp helper đăng nhập qua UI trang /login (form email + password).
 *  - Cung cấp các hàm chờ (wait) để thao tác với phần tử do Vue render động.
 *  - Tự chụp ảnh màn hình khi một test FAIL để dễ phân tích lỗi.
 *
 * Driver Chrome được Selenium Manager tải tự động, không cần cài chromedriver thủ công
 * (chỉ cần máy có trình duyệt Chrome).
 */
public abstract class E2ESupport {

	// Thời gian chờ tối đa cho một phần tử/trạng thái (Vue render động nên cần chờ).
	protected static final Duration TIMEOUT = Duration.ofSeconds(15);

	// Trình duyệt dùng chung cho cả class test (mở 1 lần, đóng khi xong).
	protected WebDriver driver;

	// Công cụ chờ đợi dùng kèm driver.
	protected WebDriverWait wait;

	@BeforeClass(alwaysRun = true)
	public void openBrowser() {
		// Chrome headless: chạy được cả trên máy có/không có màn hình, nhanh và ổn định.
		ChromeOptions options = new ChromeOptions();
		options.addArguments("--headless=new");
		options.addArguments("--window-size=1440,900");
		options.addArguments("--disable-gpu");

		driver = new ChromeDriver(options);
		wait = new WebDriverWait(driver, TIMEOUT);
	}

	@AfterClass(alwaysRun = true)
	public void closeBrowser() {
		// Luôn đóng trình duyệt kể cả khi test fail, tránh rò rỉ tiến trình chrome.
		if (driver != null) {
			driver.quit();
		}
	}

	/**
	 * Tiền đề: ChromeDriver đã khởi tạo; BASE_URL trỏ đến frontend đang chạy.
	 * Thao tác: điều hướng trình duyệt đến BASE_URL cộng với đường dẫn tương đối.
	 * Kết quả: trang Vue tương ứng được tải trong cùng tab/driver dùng chung.
	 */
	protected void open(String path) {
		driver.get(E2EConfig.BASE_URL + path);
	}

	/**
	 * Tiền đề: frontend đang chạy và form đăng nhập đã render.
	 * Thao tác: mở /login, xóa/nhập email và password rồi click nút submit.
	 * Kết quả: request đăng nhập được gửi; test gọi lớp con tiếp tục chờ điều hướng.
	 */
	protected void loginWithUi(String email, String password) {
		open("/login");
		WebElement emailInput = waitFor(By.cssSelector("input[type='email']"));
		WebElement passwordInput = waitFor(By.cssSelector("input[type='password']"));

		emailInput.clear();
		emailInput.sendKeys(email);
		passwordInput.clear();
		passwordInput.sendKeys(password);

		// Nút submit là nút chính trong form đăng nhập (class "btn p wide").
		WebElement submit = waitFor(By.cssSelector("form button[type='submit']"));
		submit.click();
	}

	/**
	 * Tiền đề: locator Selenium mô tả phần tử do Vue có thể render sau.
	 * Thao tác: dùng WebDriverWait chờ DOM chứa locator trong TIMEOUT.
	 * Kết quả: trả về WebElement hoặc ném timeout nếu phần tử không xuất hiện.
	 */
	protected WebElement waitFor(By locator) {
		return wait.until(ExpectedConditions.presenceOfElementLocated(locator));
	}

	/**
	 * Tiền đề: locator có thể đã có trong DOM nhưng chưa visible.
	 * Thao tác: chờ phần tử được ExpectedConditions xác nhận hiển thị.
	 * Kết quả: trả về WebElement đã visible để helper click/gõ/text thao tác an toàn.
	 */
	protected WebElement waitForVisible(By locator) {
		return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
	}

	/**
	 * Tiền đề: ô input đã render và cho phép chỉnh sửa.
	 * Thao tác: chờ visible, xóa nội dung cũ rồi gửi chuỗi text.
	 * Kết quả: ô input chứa text mong muốn cho test tiếp theo đọc hoặc gửi form.
	 */
	protected void type(By locator, String text) {
		WebElement element = waitForVisible(locator);
		element.clear();
		element.sendKeys(text);
	}

	/**
	 * Tiền đề: phần tử click nằm trên DOM động và cần visible.
	 * Thao tác: chờ bằng waitForVisible rồi gọi click trên phần tử.
	 * Kết quả: trình duyệt phát hành hành động click cho bước test tiếp theo chờ trạng thái.
	 */
	protected void click(By locator) {
		waitForVisible(locator).click();
	}

	/**
	 * Tiền đề: phần tử có text và đã được Vue render.
	 * Thao tác: chờ visible rồi đọc getText.
	 * Kết quả: trả về chuỗi hiển thị để test xây Assert hoặc so sánh trạng thái.
	 */
	protected String textOf(By locator) {
		return waitForVisible(locator).getText();
	}

	/**
	 * Chụp ảnh màn hình hiện tại vào thư mục backend/target/e2e-screenshots,
	 * trả về đường dẫn file đã lưu (dùng khi test fail để debug).
	 */
	protected String screenshot(String name) {
		try {
			Path dir = Path.of("target", "e2e-screenshots");
			Files.createDirectories(dir);
			byte[] image = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
			Path file = dir.resolve(name + "-" + System.currentTimeMillis() + ".png");
			Files.write(file, image);
			return file.toString();
		} catch (Exception ignored) {
			// Chụp ảnh chỉ là phụ trợ, không để lỗi chụp làm hỏng kết quả test.
			return null;
		}
	}
}
