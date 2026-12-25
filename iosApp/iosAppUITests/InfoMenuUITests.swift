import XCTest

final class InfoMenuUITests: XCTestCase {
    private let app = XCUIApplication()
    private let safari = XCUIApplication(bundleIdentifier: "com.apple.mobilesafari")
    private lazy var infoButton = app.descendants(matching: .any)["song_search_bar_info"]
    private lazy var projectItem = app.descendants(matching: .any)["song_search_bar_info_project"]
    private lazy var privacyItem = app.descendants(matching: .any)["song_search_bar_info_privacy"]

    override func setUpWithError() throws {
        continueAfterFailure = false
        app.launch()
        XCTAssertTrue(waitForElementBehindMusicPermission(infoButton, timeout: 15))
    }

    override func tearDown() {
        safari.terminate()
    }

    func testBothItems_openTheBrowser() {
        for item in [projectItem, privacyItem] {
            infoButton.tap()
            XCTAssertTrue(item.waitForExistence(timeout: 5))
            item.tap()

            XCTAssertTrue(safari.wait(for: .runningForeground, timeout: 10))
            app.activate()
            XCTAssertTrue(app.wait(for: .runningForeground, timeout: 10))
            XCTAssertTrue(item.waitForNonExistence(timeout: 5))
        }
    }

    func testDoubleTapOnTheButton_closesTheMenuAgain_andOpensNothing() {
        infoButton.doubleTap()
        sleep(2)

        XCTAssertFalse(projectItem.exists)
        XCTAssertEqual(app.state, .runningForeground)
    }
}
