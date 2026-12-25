import XCTest

/// The home screen with the app's icon and its widget.
struct HomeScreen {
    let board = XCUIApplication(bundleIdentifier: "com.apple.springboard")

    var title: XCUIElement { board.staticTexts["widget_title"].firstMatch }
    var playButton: XCUIElement { button("widget_play") }
    var permissionQuestion: XCUIElement { board.alerts.firstMatch }

    func button(_ identifier: String) -> XCUIElement {
        board.buttons[identifier].firstMatch
    }

    func show() {
        XCUIDevice.shared.press(.home)
        find(title)
    }

    /// An app that the test launches itself stays behind when the user closes it, so open it like the user does.
    func openApp() {
        let isApp = NSPredicate(format: "label == 'MusicPlayer' AND NOT value IN {'小工具', 'Widget'}")
        // The widget has an icon of its own without a size.
        func icon() -> XCUIElement? { board.icons.matching(isApp).allElementsBoundByIndex.first(where: \.isHittable) }

        XCUIDevice.shared.press(.home)
        XCUIDevice.shared.press(.home)
        if icon() == nil { board.swipeLeft() }
        icon()?.tap()
        XCTAssertTrue(XCUIApplication().wait(for: .runningForeground, timeout: 10))
    }

    /// Swipes the app away in the app switcher.
    func closeApp() {
        let bottom = board.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.999))
        let middle = board.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        bottom.press(forDuration: 0.1, thenDragTo: middle, withVelocity: 300, thenHoldForDuration: 1)
        sleep(1)

        let isCard = NSPredicate(format: "identifier BEGINSWITH 'card:com.a1573595.musicplayer:'")
        let card = board.otherElements.matching(isCard).firstMatch
        let start = card.coordinate(withNormalizedOffset: CGVector(dx: 0.3, dy: 0.5))
        let end = card.coordinate(withNormalizedOffset: CGVector(dx: 0.3, dy: -0.2))
        start.press(forDuration: 0.05, thenDragTo: end, withVelocity: .fast, thenHoldForDuration: 0)
        XCTAssertTrue(XCUIApplication().wait(for: .notRunning, timeout: 5))
    }

    /// - Parameter page: 0 for the small size and 1 for the medium one.
    func addWidget(page: Int = 0) {
        XCUIDevice.shared.press(.home)
        board.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.62)).press(forDuration: 2.5)
        button(labels: "編輯", "Edit").tap()
        button(labels: "加入小工具", "Add Widget").tap()

        let isWidgetSearch = NSPredicate(format: "placeholderValue CONTAINS '小工具' OR placeholderValue CONTAINS 'Widget'")
        let search = board.searchFields.matching(isWidgetSearch).firstMatch
        XCTAssertTrue(search.waitForExistence(timeout: 10))
        search.tap()
        search.typeText("MusicPlayer")
        board.cells.matching(NSPredicate(format: "label CONTAINS 'MusicPlayer'")).firstMatch.tap()

        let add = board.buttons.matching(NSPredicate(format: "label CONTAINS '加入小工具' OR label CONTAINS 'Add Widget'"))
        XCTAssertTrue(add.firstMatch.waitForExistence(timeout: 5))
        for _ in 0..<page { board.swipeLeft() }
        add.firstMatch.tap()
        button(labels: "完成", "Done").tap()
        XCTAssertTrue(title.waitForExistence(timeout: 10))
    }

    func removeWidget() {
        show()
        title.press(forDuration: 1.5)
        button(labels: "移除小工具", "Remove Widget").tap()
        button(labels: "移除", "Remove").tap()
        XCTAssertTrue(title.waitForNonExistence(timeout: 5))
    }

    /// The icon and the widget can be on either of the first two pages.
    private func find(_ element: XCUIElement) {
        if element.waitForExistence(timeout: 3), element.isHittable { return }
        XCUIDevice.shared.press(.home)
        if element.waitForExistence(timeout: 3), element.isHittable { return }
        board.swipeLeft()
        XCTAssertTrue(element.waitForExistence(timeout: 5))
    }

    private func button(labels: String...) -> XCUIElement {
        let button = board.buttons.matching(NSPredicate(format: "label IN %@", labels)).firstMatch
        XCTAssertTrue(button.waitForExistence(timeout: 5), "\(labels)")
        return button
    }
}
