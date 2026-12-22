import XCTest

/// Run with `TEST_RUNNER_EXPECT_LANG=zh` when the device language is any Chinese.
final class LaunchUITests: XCTestCase {
    private let expectsChinese = ProcessInfo.processInfo.environment["EXPECT_LANG"] == "zh"

    func testLoadingDiscIsDescribedInTheDeviceLanguage() {
        let app = XCUIApplication()
        app.launch()

        let loading = app.descendants(matching: .any)["song_list_loading"]
        XCTAssertTrue(loading.waitForExistence(timeout: 10))
        XCTAssertEqual(loading.label, expectsChinese ? "正在讀取歌曲" : "Loading songs")
    }
}
