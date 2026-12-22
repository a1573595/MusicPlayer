import XCTest

/// Needs at least one song in the app's Documents folder.
final class ImportPickerUITests: XCTestCase {
    private let app = XCUIApplication()

    override func setUpWithError() throws {
        continueAfterFailure = false
        app.launch()
        try XCTSkipUnless(
            waitForElementBehindMusicPermission(element("song_list"), timeout: 15),
            "No songs in the Documents folder"
        )
    }

    func testDoubleTapOnTheImportButton_opensOnePicker_andCancellingReturnsToTheList() {
        assertDoubleTapOpensOnePicker(element("song_search_bar_import"), in: app)

        XCTAssertTrue(element("song_list").exists)
        XCTAssertFalse(element("app_message").exists)
    }

    private func element(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier]
    }
}

/// Cancels the picker once: a second one behind it would keep covering the button.
func assertDoubleTapOpensOnePicker(_ button: XCUIElement, in app: XCUIApplication) {
    let picker = app.navigationBars["FullDocumentManagerViewControllerNavigationBar"]
    button.doubleTap()

    XCTAssertTrue(picker.waitForExistence(timeout: 10))
    sleep(2)
    XCTAssertEqual(app.navigationBars.matching(identifier: picker.identifier).count, 1)

    picker.buttons.allElementsBoundByIndex.last!.tap()
    XCTAssertTrue(picker.waitForNonExistence(timeout: 10))
    sleep(2)
    XCTAssertFalse(picker.exists)
    XCTAssertTrue(button.isHittable)
}
