package com.devclimb.e2e;

import org.openqa.selenium.By;
import org.testng.Assert;
import org.testng.annotations.Test;

import com.devclimb.e2e.support.E2ETwoUserSupport;

// KH-E2E-01. Đăng nhập -> tạo cộng đồng -> B tham gia -> A cảnh cáo B vượt ngưỡng -> B bị ban.
public class AuthCommunityBanE2ETest extends E2ETwoUserSupport {

	// Cộng đồng mới có giới hạn 3 cảnh cáo; backend ban khi số cảnh cáo LỚN HƠN giới hạn, tức là ở lần thứ 4.
	private static final int MAXIMUM_WARNS = 3;

	@Test(groups = { "e2e" })
	public void warningAMemberBeyondTheLimitBansThemFromTheCommunity() {
		// A mở Cài đặt -> Roles -> vai trò Member để thấy danh sách thành viên.
		asA();
		open("/community/" + communityName + "/settings");
		click(By.xpath("//button[normalize-space()='Roles']"));
		click(By.xpath("//button[contains(@class,'role')][.//span[@class='name' and normalize-space()='Member']]"));

		By warnButtonOfB = By.xpath("//ul[@class='people']/li[.//span[@class='person' and normalize-space()=\"" + nameOfB
				+ "\"]]//button[normalize-space()='Warn']");

		for (int count = 1; count <= MAXIMUM_WARNS; count++) {
			sendWarning(warnButtonOfB, count);
			String notice = "warned (" + count + " of " + MAXIMUM_WARNS + " allowed)";
			waitForVisible(By.xpath("//p[@class='dialog-notice' and contains(., '" + notice + "')]"));
		}

		// Chưa vượt ngưỡng thì B vẫn là thành viên.
		asB();
		openCommunity();
		waitForVisible(By.xpath("//button[normalize-space()='Create post']"));

		asA();
		sendWarning(warnButtonOfB, MAXIMUM_WARNS + 1);
		waitForVisible(By.xpath("//p[@class='dialog-notice' and contains(., 'was banned')]"));

		asB();
		openCommunity();
		waitForVisible(By.xpath("//span[contains(@class,'pill') and normalize-space()='Banned']"));
		Assert.assertTrue(driverB.findElements(By.xpath("//button[normalize-space()='Create post']")).isEmpty(),
				"Người bị ban không được đăng bài");
		Assert.assertTrue(driverB.findElements(By.xpath("//button[normalize-space()='Join']")).isEmpty(),
				"Người bị ban không được tham gia lại");
	}

	private void sendWarning(By warnButton, int count) {
		click(warnButton);
		type(By.id("warn-content"), "Cảnh cáo E2E lần " + count);
		click(By.xpath("//button[normalize-space()='Send warning']"));
	}
}
