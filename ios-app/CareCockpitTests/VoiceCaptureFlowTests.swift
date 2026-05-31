import XCTest
import SwiftData
@testable import CareCockpit

// 语音速记降级与「确认才落库」单测（A3 / R11 R12）。用 fake transcriber 注入，不碰真实 Speech 框架。
@MainActor
final class VoiceCaptureFlowTests: XCTestCase {

    // MARK: Fake transcriber（注入用，可配置各种能力/授权/转写结果）

    private final class FakeVoiceTranscriber: VoiceTranscribing {
        var available: Bool
        var status: VoiceAuthStatus
        var grantOnRequest: Bool
        var result: Result<String, Error>

        init(available: Bool = true,
             status: VoiceAuthStatus = .authorized,
             grantOnRequest: Bool = true,
             result: Result<String, Error> = .success("心慌发作，强度7")) {
            self.available = available
            self.status = status
            self.grantOnRequest = grantOnRequest
            self.result = result
        }

        func isAvailable() -> Bool { available }
        func authorizationStatus() async -> VoiceAuthStatus { status }
        func requestAuthorization() async -> Bool { grantOnRequest }
        func startTranscription() async throws -> String { try result.get() }
        func stopTranscription() {}
    }

    // MARK: 内存上下文

    @MainActor
    private func makeContext() throws -> ModelContext {
        let schema = Schema([
            DailyCheckIn.self, AnxietyEpisode.self, MedicationLog.self,
            MedicationItem.self, DoseChange.self, StudyFrictionLog.self,
            SleepSession.self, AppSettings.self
        ])
        let config = ModelConfiguration(isStoredInMemoryOnly: true)
        let container = try ModelContainer(for: schema, configurations: [config])
        return ModelContext(container)
    }

    // MARK: 降级（R12）

    func testUnavailableTranscriberEntersUnavailablePhase() async {
        let vm = VoiceCaptureViewModel(transcriber: FakeVoiceTranscriber(available: false))
        XCTAssertFalse(vm.isVoiceAvailable)
        await vm.startRecording()
        XCTAssertEqual(vm.phase, .unavailable)
        XCTAssertNil(vm.draft, "不可用时不产生草稿")
    }

    func testDeniedAuthorizationEntersDeniedPhase() async {
        let fake = FakeVoiceTranscriber(status: .denied, grantOnRequest: false)
        let vm = VoiceCaptureViewModel(transcriber: fake)
        await vm.startRecording()
        XCTAssertEqual(vm.phase, .denied)
        XCTAssertNil(vm.draft)
    }

    func testRecognitionErrorDoesNotCrashAndReturnsToIdle() async {
        let fake = FakeVoiceTranscriber(result: .failure(VoiceTranscriptionError.recognitionFailed))
        let vm = VoiceCaptureViewModel(transcriber: fake)
        await vm.startRecording()
        XCTAssertEqual(vm.phase, .idle)
        XCTAssertNotNil(vm.resultMessage)
    }

    // MARK: 正常转写 → 预览 → 确认才落库

    func testSuccessfulTranscriptionProducesPreviewDraft() async {
        let vm = VoiceCaptureViewModel(transcriber: FakeVoiceTranscriber())
        await vm.startRecording()
        XCTAssertEqual(vm.phase, .previewing)
        XCTAssertEqual(vm.draft?.recordType, .anxiety)
        XCTAssertEqual(vm.draft?.isConfirmed, false, "转写完成只生成未确认草稿")
    }

    func testConfirmAndSaveInsertsRecord() async throws {
        let context = try makeContext()
        let vm = VoiceCaptureViewModel(transcriber: FakeVoiceTranscriber())
        await vm.startRecording()
        let saved = vm.confirmAndSave(into: context)
        XCTAssertTrue(saved)
        let episodes = try context.fetch(FetchDescriptor<AnxietyEpisode>())
        XCTAssertEqual(episodes.count, 1)
        XCTAssertEqual(episodes.first?.intensity, 7)
    }

    func testUnconfirmedDraftIsNeverWritten() throws {
        let context = try makeContext()
        // 直接造一个未确认草稿喂给 Composer，必须被护栏拦下。
        let draft = VoiceDraft(transcript: "心慌", recordType: .anxiety, confidence: 0.7, isConfirmed: false)
        let outcome = VoiceDraftComposer.insert(draft, into: context, now: Date())
        XCTAssertEqual(outcome, .rejectedUnconfirmed)
        let episodes = try context.fetch(FetchDescriptor<AnxietyEpisode>())
        XCTAssertTrue(episodes.isEmpty, "未确认草稿绝不落库")
    }

    func testUnknownTypeIsNotWritten() throws {
        let context = try makeContext()
        let draft = VoiceDraft(transcript: "无关内容", recordType: .unknown, confidence: 0, isConfirmed: true)
        let outcome = VoiceDraftComposer.insert(draft, into: context, now: Date())
        XCTAssertEqual(outcome, .rejectedUnknownType)
    }

    func testDiscardDraftReturnsToIdleWithoutWriting() async throws {
        let context = try makeContext()
        let vm = VoiceCaptureViewModel(transcriber: FakeVoiceTranscriber())
        await vm.startRecording()
        vm.discardDraft()
        XCTAssertNil(vm.draft)
        XCTAssertEqual(vm.phase, .idle)
        let episodes = try context.fetch(FetchDescriptor<AnxietyEpisode>())
        XCTAssertTrue(episodes.isEmpty)
    }

    // MARK: Noop 降级实现

    func testNoopTranscriberThrowsUnavailable() async {
        let noop = NoopVoiceTranscriber()
        XCTAssertFalse(noop.isAvailable())
        let status = await noop.authorizationStatus()
        XCTAssertEqual(status, .unavailable)
        do {
            _ = try await noop.startTranscription()
            XCTFail("Noop 应抛 unavailable")
        } catch {
            XCTAssertEqual(error as? VoiceTranscriptionError, .unavailable)
        }
    }
}
