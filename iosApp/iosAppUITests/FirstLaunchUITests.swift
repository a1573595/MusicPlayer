import XCTest

/// Needs an app without songs, so uninstall it first.
/// Run with `TEST_RUNNER_EXPECT_LANG=zh` when the device language is any Chinese.
final class FirstLaunchUITests: XCTestCase {
    private let expectsChinese = ProcessInfo.processInfo.environment["EXPECT_LANG"] == "zh"

    private let app = XCUIApplication()
    private lazy var searchInput = element("song_search_bar_input")
    private lazy var emptyMessage = element("song_list_empty_message")
    private lazy var importButton = element("song_list_empty_import")

    override func setUpWithError() throws {
        continueAfterFailure = false
        app.resetAuthorizationStatus(for: .mediaLibrary)
        app.launch()
    }

    func testRefusedPermission_leavesTheAppUsable_andIsNotAskedForAgain() {
        assertQuestionIsShownOverTheEmptyScreen()
        let explanation = musicPermissionAlert.staticTexts.allElementsBoundByIndex.map(\.label).joined()
        XCTAssertTrue(explanation.contains(expectsChinese ? "歌曲只在這台裝置上讀取" : "read only on this device"), explanation)

        musicPermissionAlert.buttons.element(boundBy: 0).tap()

        XCTAssertTrue(emptyMessage.waitForExistence(timeout: 10))
        XCTAssertEqual(emptyMessage.label, expectsChinese ? "未找到歌曲" : "No song found")
        XCTAssertEqual(app.alerts.count, 0)
        XCTAssertEqual(importButton.label, expectsChinese ? "匯入歌曲" : "Import songs")
        assertDoubleTapOpensOnePicker(importButton, in: app)
        XCTAssertTrue(emptyMessage.exists)

        app.terminate()
        app.launch()
        XCTAssertTrue(emptyMessage.waitForExistence(timeout: 10))
        XCTAssertFalse(musicPermissionAlert.waitForExistence(timeout: 3))
        XCTAssertEqual(app.state, .runningForeground)
    }

    func testGrantedPermission_showsTheEmptyMessage() {
        assertQuestionIsShownOverTheEmptyScreen()

        musicPermissionAlert.buttons.element(boundBy: 1).tap()

        XCTAssertTrue(emptyMessage.waitForExistence(timeout: 10))
        XCTAssertEqual(app.state, .runningForeground)
    }

    private func assertQuestionIsShownOverTheEmptyScreen() {
        XCTAssertTrue(musicPermissionAlert.waitForExistence(timeout: 10))
        XCTAssertTrue(searchInput.exists)
        for identifier in ["song_list_empty_message", "song_list_loading", "song_list"] {
            XCTAssertFalse(element(identifier).exists, identifier)
        }
    }

    private func element(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier]
    }
}
