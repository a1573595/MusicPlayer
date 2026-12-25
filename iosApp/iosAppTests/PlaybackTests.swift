import AVFoundation
import MediaPlayer
import Shared
import XCTest

@MainActor
final class PlaybackTests: XCTestCase {
    private let player = IosPlayerKt.player
    private let documents = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]

    private var startedPlayer: AVPlayer?
    private var observer: NSObjectProtocol?
    private var sentInfo: [NSDictionary] = []

    override func setUp() async throws {
        try await super.setUp()
        observer = NotificationCenter.default.addObserver(
            forName: AVPlayer.rateDidChangeNotification,
            object: nil,
            queue: .main
        ) { [weak self] notification in
            MainActor.assumeIsolated { self?.startedPlayer = notification.object as? AVPlayer }
        }
        try await loadSongs(["A", "B", "C"])
    }

    override func tearDown() async throws {
        observer.map(NotificationCenter.default.removeObserver)
        try await loadSongs([])
        try await super.tearDown()
    }

    func testPlayingAdvancesAndNowPlayingShowsTheSong() async throws {
        player.play(position: 0)

        try await wait("A plays for 2 seconds") { self.state.isPlaying && self.player.progress() >= 2 }
        XCTAssertEqual(nowPlaying(MPMediaItemPropertyTitle) as? String, "A")
        XCTAssertEqual(nowPlaying(MPMediaItemPropertyPlaybackDuration) as? Double ?? 0, 20, accuracy: 0.1)
        XCTAssertEqual(nowPlaying(MPNowPlayingInfoPropertyPlaybackRate) as? Double, 1)
    }

    func testSeekReportsTheTargetAtOnceAndKeepsPlayingFromThere() async throws {
        player.play(position: 0)
        try await wait("A plays for 3 seconds") { self.player.progress() >= 3 }

        player.seekTo(progress: 12)

        XCTAssertEqual(player.progress(), 12)
        XCTAssertEqual(nowPlaying(MPNowPlayingInfoPropertyElapsedPlaybackTime) as? Double, 12)
        try await watch(seconds: 1.5) { XCTAssertGreaterThanOrEqual(self.player.progress(), 12) }
        XCTAssertGreaterThanOrEqual(player.progress(), 13)
        XCTAssertTrue(state.isPlaying)
    }

    func testPauseKeepsThePositionAndResumesFromIt() async throws {
        player.play(position: 0)
        try await wait("A plays for 2 seconds") { self.player.progress() >= 2 }

        player.pause()
        let position = player.progress()
        try await watch(seconds: 1) { XCTAssertEqual(self.player.progress(), position) }
        XCTAssertEqual(nowPlaying(MPNowPlayingInfoPropertyPlaybackRate) as? Double, 0)

        player.togglePlay()
        try await wait("A resumes") { self.state.isPlaying && self.player.progress() >= position + 1 }
        XCTAssertLessThanOrEqual(player.progress(), position + 2)
    }

    func testSongThatEndsIsFollowedByTheNextWithoutAPause() async throws {
        player.play(position: 0)
        try await wait("A plays") { self.state.isPlaying }
        player.seekTo(progress: 18)

        try await wait("B plays") {
            XCTAssertTrue(self.state.isPlaying)
            return self.state.currentSong?.name == "B" && self.player.progress() == 1
        }
        try await watch(seconds: 1) { XCTAssertTrue(self.state.isPlaying) }
        XCTAssertEqual(nowPlaying(MPMediaItemPropertyTitle) as? String, "B")
    }

    func testRepeatedSongStartsOverAtZero() async throws {
        player.toggleRepeat()
        defer { player.toggleRepeat() }
        player.play(position: 0)
        try await wait("A plays") { self.state.isPlaying }
        player.seekTo(progress: 18)
        try await wait("A nears its end") { self.player.progress() == 19 }

        try await wait("A starts over") { self.player.progress() == 1 }
        XCTAssertEqual(state.currentSong?.name, "A")
    }

    func testFiveRemoteCommands() async throws {
        let center = MPRemoteCommandCenter.shared()

        try trigger(center.playCommand)
        try await wait("play") { self.state.isPlaying && self.state.currentSong?.name == "A" }

        try trigger(center.pauseCommand)
        try await wait("pause") { !self.state.isPlaying }

        try trigger(center.togglePlayPauseCommand)
        try await wait("toggle to play") { self.state.isPlaying }

        try trigger(center.nextTrackCommand)
        try await wait("next") { self.state.isPlaying && self.state.currentSong?.name == "B" }

        try trigger(center.previousTrackCommand)
        try await wait("previous") { self.state.isPlaying && self.state.currentSong?.name == "A" }

        try trigger(center.togglePlayPauseCommand)
        try await wait("toggle to pause") { !self.state.isPlaying }
    }

    func testRemotePlayWhilePlaying_changesNothing() async throws {
        player.play(position: 0)
        try await wait("A plays for 1 second") { self.player.progress() >= 1 }
        player.pause()
        player.togglePlay()
        try await wait("A plays on") { self.state.isPlaying && self.player.progress() >= 4 }

        try trigger(MPRemoteCommandCenter.shared().playCommand)

        try await watch(seconds: 1.5) { XCTAssertGreaterThanOrEqual(self.player.progress(), 4) }
        XCTAssertGreaterThanOrEqual(player.progress(), 5)
        XCTAssertTrue(state.isPlaying)
    }

    func testPlayingAgainFromTheSamePlace_isNewToTheSystem() async throws {
        let observation = MPNowPlayingInfoCenter.default().observe(\.nowPlayingInfo) { [weak self] center, _ in
            MainActor.assumeIsolated { self?.sentInfo.append((center.nowPlayingInfo ?? [:]) as NSDictionary) }
        }
        defer { observation.invalidate() }
        player.toggleRepeat()
        defer { player.toggleRepeat() }

        // iOS skips the second of these, because its own time is still close.
        for count in 1...2 {
            player.play(position: 0)
            try await wait("A starts") { self.sentStarts.count == count }
        }
        for round in 3...5 {
            try await wait("A plays for 2 seconds") { self.player.progress() == 2 }
            NotificationCenter.default.post(
                name: AVPlayerItem.didPlayToEndTimeNotification,
                object: try systemPlayer().currentItem
            )
            try await wait("round \(round)") { self.sentStarts.count == round }
            XCTAssertTrue(sentInfo.suffix(2).allSatisfy(isPlaying), "The lock screen shows a pause")
        }

        try await wait("A plays for 2 seconds") { self.player.progress() == 2 }
        player.pause()
        player.togglePlay()
        try await wait("A resumes") { self.sentStarts.count == 6 }
        for count in 7...8 {
            player.play(position: 0)
            try await wait("A is loaded again") { self.sentStarts.count == count }
        }

        player.seekTo(progress: 12)
        player.seekTo(progress: 12)
        XCTAssertEqual(sentStarts.count, 10)

        // iOS takes 0.01 seconds for no difference, and 0.05 for one. It may have skipped the start in between.
        for distance in 1...2 {
            for (previous, start) in zip(sentStarts, sentStarts.dropFirst(distance)) {
                XCTAssertGreaterThan(abs(start - previous), 0.05, "\(sentStarts)")
            }
        }
    }

    func testInterruptionWhilePlaying_pausesThenResumes() async throws {
        player.play(position: 0)
        try await wait("A plays for 1 second") { self.player.progress() >= 1 }

        postInterruption(.began)
        try await wait("paused") { !self.state.isPlaying }
        let position = player.progress()
        postInterruption(.ended)

        try await wait("resumed") { self.state.isPlaying && self.player.progress() >= position + 1 }
        XCTAssertEqual(state.currentSong?.name, "A")
    }

    func testInterruptionWhilePaused_staysPaused() async throws {
        postInterruption(.began)
        postInterruption(.ended)

        try await watch(seconds: 1) { XCTAssertFalse(self.state.isPlaying) }
    }

    func testPausingDuringAnInterruption_staysPaused() async throws {
        player.play(position: 0)
        try await wait("A plays") { self.state.isPlaying }

        postInterruption(.began)
        try await wait("paused") { !self.state.isPlaying }
        player.pause()
        postInterruption(.ended)

        try await watch(seconds: 1) { XCTAssertFalse(self.state.isPlaying) }
    }

    func testInterruptionThatMayNotResume_staysPaused() async throws {
        player.play(position: 0)
        try await wait("A plays") { self.state.isPlaying }

        postInterruption(.began)
        postInterruption(.ended, options: [])

        try await watch(seconds: 1) { XCTAssertFalse(self.state.isPlaying) }
    }

    func testPlayerStoppedByTheSystem_showsAsPaused() async throws {
        player.play(position: 0)
        try await wait("A plays for 1 second") { self.player.progress() >= 1 }

        try systemPlayer().pause()

        try await wait("paused") { !self.state.isPlaying }
        XCTAssertEqual(nowPlaying(MPNowPlayingInfoPropertyPlaybackRate) as? Double, 0)
    }

    func testDeletedSongIsSkippedAndTheNextStartsAtZero() async throws {
        player.play(position: 0)
        try await wait("A plays for 2 seconds") { self.player.progress() >= 2 }
        player.pause()
        try FileManager.default.removeItem(at: documents.appendingPathComponent("A.wav"))

        player.play(position: 0)

        XCTAssertEqual(player.progress(), 0)
        try await wait("B plays") { self.state.isPlaying && self.state.currentSong?.name == "B" }
        XCTAssertEqual(state.songs?.map(\.name), ["B", "C"])
    }

    func testLateFailureOfThePreviousSong_doesNotStopTheCurrentOne() async throws {
        player.play(position: 0)
        try await wait("A plays") { self.state.isPlaying }
        let previousItem = try XCTUnwrap(try systemPlayer().currentItem)
        player.skipToNext()
        try await wait("B plays") { self.state.isPlaying && self.player.progress() >= 1 }

        NotificationCenter.default.post(name: AVPlayerItem.failedToPlayToEndTimeNotification, object: previousItem)

        try await watch(seconds: 1) { XCTAssertTrue(self.state.isPlaying) }
        XCTAssertEqual(state.currentSong?.name, "B")
        XCTAssertEqual(state.songs?.count, 3)
    }

    func testFailureWhilePlaying_removesTheSongAndPlaysTheNext() async throws {
        player.play(position: 0)
        try await wait("A plays for 1 second") { self.player.progress() >= 1 }

        NotificationCenter.default.post(
            name: AVPlayerItem.failedToPlayToEndTimeNotification,
            object: try systemPlayer().currentItem
        )

        try await wait("B plays") { self.state.isPlaying && self.state.currentSong?.name == "B" }
        XCTAssertEqual(state.songs?.map(\.name), ["B", "C"])
    }

    func testReturnAfterAnEarlierSongWasDeleted_keepsPlayingAndKeepsTheOrder() async throws {
        player.play(position: 1)
        try await wait("B plays for 2 seconds") { self.player.progress() >= 2 }
        try FileManager.default.removeItem(at: documents.appendingPathComponent("A.wav"))

        leaveAndReturn()

        try await wait("A is gone") {
            XCTAssertTrue(self.state.isPlaying)
            XCTAssertGreaterThanOrEqual(self.player.progress(), 2)
            return self.state.songs?.map(\.name) == ["B", "C"]
        }
        XCTAssertEqual(state.currentSong?.name, "B")
        try await wait("B plays on") { self.player.progress() >= 4 }

        player.skipToNext()
        try await wait("C plays") { self.state.isPlaying && self.state.currentSong?.name == "C" }
    }

    func testReturnAfterThePlayingSongWasDeleted_playsTheOneAfterIt() async throws {
        player.play(position: 1)
        try await wait("B plays for 3 seconds") { self.player.progress() >= 3 }
        try FileManager.default.removeItem(at: documents.appendingPathComponent("B.wav"))
        try await watch(seconds: 1) { XCTAssertTrue(self.state.isPlaying) }

        leaveAndReturn()

        try await wait("C plays from the start") {
            self.state.currentSong?.name == "C" && self.state.isPlaying && self.player.progress() == 1
        }
        XCTAssertEqual(state.songs?.map(\.name), ["A", "C"])
    }

    func testFilePicker_doesNotReadTheSongsAgain_butTheNextReturnDoes() async throws {
        let scene = try XCTUnwrap(UIApplication.shared.connectedScenes.first as? UIWindowScene)
        let screen = try XCTUnwrap(scene.windows.first?.rootViewController)
        let picker = UIDocumentPickerViewController(forOpeningContentTypes: [.audio], asCopy: true)
        try wav(seconds: 20).write(to: documents.appendingPathComponent("D.wav"))

        await withCheckedContinuation { opened in screen.present(picker, animated: true) { opened.resume() } }
        try await watch(seconds: 2) { XCTAssertEqual(self.state.songs?.count, 3) }
        await screen.dismiss(animated: true)
        try await watch(seconds: 2) { XCTAssertEqual(self.state.songs?.count, 3) }

        leaveAndReturn()
        try await wait("D is found") { self.state.songs?.map(\.name) == ["A", "B", "C", "D"] }
    }

    // MARK: - Helpers

    private var state: PlaybackState { player.state.value as! PlaybackState }

    private func leaveAndReturn() {
        NotificationCenter.default.post(name: UIApplication.didEnterBackgroundNotification, object: UIApplication.shared)
        NotificationCenter.default.post(name: UIApplication.willEnterForegroundNotification, object: UIApplication.shared)
    }

    private func nowPlaying(_ key: String) -> Any? {
        MPNowPlayingInfoCenter.default().nowPlayingInfo?[key]
    }

    private var sentStarts: [Double] {
        sentInfo.filter(isPlaying).compactMap { $0[MPNowPlayingInfoPropertyElapsedPlaybackTime] as? Double }
    }

    private func isPlaying(_ info: NSDictionary) -> Bool {
        info[MPNowPlayingInfoPropertyPlaybackRate] as? Double == 1
    }

    /// Only the system can trigger a remote command through public API, so this test uses private API.
    private func trigger(_ command: MPRemoteCommand) throws {
        let event = try XCTUnwrap(command.perform(NSSelectorFromString("newCommandEvent"))).takeRetainedValue()
        let completion: @convention(block) (AnyObject?) -> Void = { _ in }
        command.perform(
            NSSelectorFromString("invokeCommandWithEvent:completion:"),
            with: event,
            with: completion
        )
    }

    /// The player inside the engine, taken from the notification it sends when it starts.
    private func systemPlayer() throws -> AVPlayer {
        try XCTUnwrap(startedPlayer)
    }

    private func loadSongs(_ names: [String]) async throws {
        #if !targetEnvironment(simulator)
        try XCTSkipIf(true, "Deletes every file in the Documents folder, so it only runs on a simulator")
        #endif
        player.pause()
        for file in try FileManager.default.contentsOfDirectory(at: documents, includingPropertiesForKeys: nil) {
            try FileManager.default.removeItem(at: file)
        }
        for name in names {
            try wav(seconds: 20).write(to: documents.appendingPathComponent("\(name).wav"))
        }

        player.reloadSongs()
        try await wait("songs load") { !self.state.isLoading }
        XCTAssertEqual(state.songs?.map(\.name), names)
    }

    private func wav(seconds: Int) -> Data {
        let sampleRate = 8000
        let samples = (0..<seconds * sampleRate).map { Int16(1000 * sin(Double($0) * 0.35)) }
        let size = UInt32(samples.count * 2)

        var data = Data("RIFF".utf8)
        func append<T: FixedWidthInteger>(_ value: T) {
            withUnsafeBytes(of: value.littleEndian) { data.append(contentsOf: $0) }
        }
        append(36 + size)
        data.append(Data("WAVEfmt ".utf8))
        append(UInt32(16))
        append(UInt16(1))
        append(UInt16(1))
        append(UInt32(sampleRate))
        append(UInt32(sampleRate * 2))
        append(UInt16(2))
        append(UInt16(16))
        data.append(Data("data".utf8))
        append(size)
        samples.forEach { append($0) }
        return data
    }

    private func postInterruption(
        _ type: AVAudioSession.InterruptionType,
        options: AVAudioSession.InterruptionOptions = .shouldResume
    ) {
        NotificationCenter.default.post(
            name: AVAudioSession.interruptionNotification,
            object: AVAudioSession.sharedInstance(),
            userInfo: [
                AVAudioSessionInterruptionTypeKey: NSNumber(value: type.rawValue),
                AVAudioSessionInterruptionOptionKey: NSNumber(value: options.rawValue)
            ]
        )
    }

    private func wait(_ what: String, until condition: () -> Bool) async throws {
        let deadline = Date().addingTimeInterval(8)
        while !condition() {
            guard Date() < deadline else {
                XCTFail("Timed out: \(what). \(state), progress \(player.progress())")
                throw CancellationError()
            }
            try await Task.sleep(for: .milliseconds(50))
        }
    }

    private func watch(seconds: Double, check: () -> Void) async throws {
        let end = Date().addingTimeInterval(seconds)
        while Date() < end {
            check()
            try await Task.sleep(for: .milliseconds(50))
        }
    }
}
