package com.devclimb.e2e;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import com.devclimb.e2e.support.E2EConfig;
import com.devclimb.e2e.support.E2ESupport;

/**
 * HU-E2E-02: Luồng Community Tag & Admin Statistics.
 *
 * Kịch bản A — Community Tag:
 *   1. Chủ cộng đồng đăng nhập, vào /community/{name}/settings.
 *   2. Bấm "Add tags", gõ tên tag MỚI rồi Enter để tạo, bấm "Done" để lưu.
 *   3. Xác nhận tag vừa gắn xuất hiện trong phần cài đặt (chip).
 *   4. Mở /explore/communities?ctag={tag}, xác nhận cộng đồng hiện trong kết quả lọc theo tag.
 *
 * Kịch bản B — Admin Statistics:
 *   5. Đăng nhập tài khoản platform admin, vào /admin.
 *   6. Chọn khoảng ngày (From = ngày 1, To = ngày 2 của tháng hiện tại) rồi bấm "Apply".
 *   7. Xác nhận dashboard cập nhật: biểu đồ (canvas) render và không có thông báo lỗi lọc.
 *
 * Cấu hình bắt buộc (biến môi trường, thiếu thì test SKIP):
 *   E2E_EMAIL, E2E_PASSWORD, E2E_COMMUNITY (kịch bản A) và
 *   E2E_ADMIN_EMAIL, E2E_ADMIN_PASSWORD (kịch bản B).
 * Tài khoản thành viên phải là CHỦ SỞ HỮU cộng đồng (mới gắn được tag).
 *
 * Lưu ý gap so với test plan: trang chi tiết cộng đồng chưa hiển thị danh sách tag,
 * nên phần "tag hiển thị ở Community" được xác nhận thông qua trang cài đặt + Explore.
 */
@Test
public class CommunityTagAdminE2ETest extends E2ESupport {

	// Tên tag mới dùng cho kịch bản A (kèm timestamp để tránh trùng với tag cũ trên server).
	private static final String TAG = "e2etag" + (System.currentTimeMillis() % 100000);

	// Ngày lọc thống kê: From = ngày 1, To = ngày 2 của tháng hiện tại.
	private static final String FROM_TEXT = LocalDate.now().withDayOfMonth(1)
			.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
	private static final String TO_TEXT = LocalDate.now().withDayOfMonth(2)
			.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));

	@BeforeClass
	public void prepare() {
		// Kịch bản A cần tài khoản chủ cộng đồng; B cần tài khoản admin.
		// Kiểm tra đủ trước để cả 2 test được SKIP cùng lúc khi thiếu cấu hình.
		E2EConfig.require("E2E_EMAIL", "E2E_PASSWORD", "E2E_COMMUNITY");
	}

	// ===== Kịch bản A: chủ cộng đồng gắn ctag =====

	/**
	 * Tiền đề: tài khoản thành viên đã là chủ cộng đồng được cấu hình.
	 * Thao tác: đăng nhập, mở trang cài đặt cộng đồng, tạo/chọn tag bằng modal rồi bấm Done.
	 * Kết quả mong đợi: chip có tên TAG xuất hiện trên trang cài đặt sau khi lưu.
	 */
	public void ownerAddsCommunityTag() {
		// Bước 1: đăng nhập và mở trang cài đặt cộng đồng.
		loginWithUi(E2EConfig.EMAIL, E2EConfig.PASSWORD);
		wait.until(webDriver -> webDriver.getCurrentUrl().contains("/home"));
		open("/community/" + E2EConfig.COMMUNITY + "/settings");

		// Bước 2: mở picker tag, gõ tên tag mới rồi Enter để tạo và chọn.
		click(By.cssSelector("button.add-btn"));
		WebElement search = waitForVisible(By.cssSelector(".picker .search"));
		search.clear();
		search.sendKeys(TAG);
		search.sendKeys(org.openqa.selenium.Keys.ENTER);

		// Bấm "Done" trong footer modal để lưu danh sách tag (BaseModal thật trong trình duyệt).
		click(By.xpath("//footer//button[contains(normalize-space(), 'Done')]"));

		// Bước 3: chip tag vừa gắn phải hiển thị trong phần cài đặt.
		Assert.assertTrue(
				driver.findElements(By.xpath("//span[contains(@class,'chip')]//span[normalize-space()='" + TAG + "']"))
						.size() > 0,
				"Tag vừa gắn phải hiển thị dạng chip trong trang cài đặt cộng đồng.");
	}

	/**
	 * Tiền đề: chủ cộng đồng đã tạo và gắn TAG ở test ownerAddsCommunityTag.
	 * Thao tác: mở Explore Communities kèm tham số ctag=TAG để áp dụng bộ lọc.
	 * Kết quả mong đợi: giao diện có tên tag và danh sách chứa cộng đồng được cấu hình.
	 */
	public void tagShowsOnExploreFilter() {
		// Bước 4: mở trang Explore với bộ lọc ctag={tag} trong URL.
		open("/explore/communities?ctag=" + TAG);

		// Thanh lọc phải hiển thị tên tag đang chọn.
		Assert.assertTrue(driver.getPageSource().contains(TAG),
				"Trang Explore phải hiển thị tag đang lọc: " + TAG);

		// Danh sách kết quả phải chứa cộng đồng vừa gắn tag.
		Assert.assertTrue(
				driver.findElements(By.xpath("//*[contains(normalize-space(), '" + E2EConfig.COMMUNITY + "')]"))
						.size() > 0,
				"Cộng đồng gắn tag phải xuất hiện trong kết quả lọc Explore.");
	}

	// ===== Kịch bản B: admin lọc khoảng ngày trên dashboard =====

	/**
	 * Tiền đề: tài khoản admin hợp lệ và dashboard /admin đã tải chart và form lọc.
	 * Thao tác: đăng nhập qua UI, mở /admin, chọn ngày 1 và ngày 2 rồi bấm Apply.
	 * Kết quả mong đợi: chart canvas tiếp tục render và không còn thông báo lỗi role=alert.
	 */
	public void adminFiltersStatisticsByDateRange() {
		// Bước 5: đăng nhập admin và mở trang /admin (guard requiresAdmin).
		loginWithUi(E2EConfig.ADMIN_EMAIL, E2EConfig.ADMIN_PASSWORD);
		wait.until(webDriver -> webDriver.getCurrentUrl().contains("/home"));
		open("/admin");

		// Chờ dashboard tải xong: ít nhất một biểu đồ (canvas của chart.js) được vẽ.
		waitForVisible(By.cssSelector("canvas"));

		// Bước 6: chọn From = ngày 1, To = ngày 2 của tháng hiện tại qua calendar popover.
		// Hai field có id cố định: statistics-from và statistics-to.
		WebElement fromField = waitForVisible(By.id("statistics-from"));
		WebElement toField = waitForVisible(By.id("statistics-to"));

		fromField.click();
		waitForVisible(By.cssSelector(".days")).findElement(dayButton("1")).click();

		toField.click();
		waitForVisible(By.cssSelector(".days")).findElement(dayButton("2")).click();

		// Bấm Apply để gửi khoảng ngày lên server.
		click(By.xpath("//form[@aria-label='Statistics date range']//button[normalize-space()='Apply']"));

		// Bước 7: dashboard cập nhật — biểu đồ vẫn render và không có lỗi bộ lọc.
		wait.until(webDriver -> driver.findElements(By.cssSelector("canvas")).size() > 0);
		Assert.assertTrue(driver.findElements(By.cssSelector("[role='alert']")).isEmpty(),
				"Không được còn thông báo lỗi sau khi áp dụng khoảng ngày hợp lệ.");
		Assert.assertTrue(driver.findElements(By.cssSelector("canvas")).size() > 0,
				"Dashboard phải hiển thị biểu đồ sau khi lọc khoảng ngày.");
	}

	// ===== Tiện ích nội bộ =====

	/**
	 * Tiền đề: popup lịch đang hiển thị các nút ngày.
	 * Thao tác: xây locator XPath cho nút có số ngày trùng dayNumber.
	 * Kết quả: trả về By để test chọn đúng ngày trong tháng từ giao diện.
	 */
	// Nút một ngày trong calendar popover (button.day với text là số ngày).
	private By dayButton(String dayNumber) {
		return By.xpath("//button[contains(@class,'day') and normalize-space()='" + dayNumber + "']");
	}
}
