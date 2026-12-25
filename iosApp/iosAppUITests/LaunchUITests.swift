import XCTest

/// Run with `TEST_RUNNER_EXPECT_LANG=zh` when the device language is any Chinese.
final class LaunchUITests: XCTestCase {
    private let expectsChinese = ProcessInfo.processInfo.environment["EXPECT_LANG"] == "zh"

    func testSearchHintIsInTheDeviceLanguage() {
        let app = XCUIApplication()
        app.launch()

        let hint = app.descendants(matching: .any)["song_search_bar_hint"]
        XCTAssertTrue(hint.waitForExistence(timeout: 10))
        XCTAssertEqual(hint.label, expectsChinese ? "搜尋音樂" : "Search song")
    }
}
