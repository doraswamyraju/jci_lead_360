import SwiftUI
import UIKit

/// Instant Exchange QR Code Modal Dialog with Custom Event QR Creator:
/// - Switch between General Digital Card or create/select ANY Custom Event / Program QR
/// - Scanning an Event QR automatically tags the visitor contact with that exact event/program
/// - Copy direct URL, Native ShareSheet, Save 600x600 QR to Photos, Safari preview, Test Push Alert
struct ExchangeQrDialogView: View {
    let userName: String
    let chapterName: String
    let userId: String
    var onDismiss: () -> Void
    var onOpenFullScanner: () -> Void

    @ObservedObject private var pushManager = PushNotificationManager.shared
    @State private var copiedToClipboard = false
    @State private var savedToPhotos = false
    @State private var showTestNotificationSuccess = false

    // Custom Event QR State
    @State private var selectedEventName: String = ""
    @State private var customEventInput: String = ""
    @State private var showCustomEventInput: Bool = false
    @State private var savedCustomEvents: [String] = []

    private let defaultEventPresets = [
        "Installation 2027",
        "Zonecon 2027",
        "GBM #1",
        "B2B Networking Expo"
    ]

    var activeEventName: String? {
        let trimmed = selectedEventName.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }

    var exchangeUrl: String {
        QrCodeGenerator.buildExchangeUrl(leaderId: userId, eventName: activeEventName)
    }

    var allEventOptions: [String] {
        var list: [String] = []
        for item in savedCustomEvents + defaultEventPresets {
            if !list.contains(where: { $0.caseInsensitiveCompare(item) == .orderedSame }) {
                list.append(item)
            }
        }
        return list
    }

    var body: some View {
        ZStack {
            Color.black.opacity(0.6)
                .ignoresSafeArea()
                .onTapGesture {
                    onDismiss()
                }

            ScrollView(showsIndicators: false) {
                VStack(spacing: 12) {
                    // MARK: - Title Row
                    HStack(spacing: 10) {
                        ZStack {
                            Circle()
                                .fill(
                                    LinearGradient(
                                        colors: [Color(hex: "0097D8"), Color(hex: "002F6C")],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                )
                                .frame(width: 36, height: 36)

                            Image(systemName: "qrcode")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(.white)
                        }

                        VStack(alignment: .leading, spacing: 2) {
                            Text("Exchange Contacts")
                                .font(.system(size: 17, weight: .heavy))
                                .foregroundColor(Color(hex: "0F172A"))

                            Text(chapterName.isEmpty ? "President Digital Card" : "President • \(chapterName)")
                                .font(.system(size: 11, weight: .medium))
                                .foregroundColor(Color(hex: "64748B"))
                                .lineLimit(1)
                        }

                        Spacer()

                        Button(action: onDismiss) {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 22))
                                .foregroundColor(Color(hex: "94A3B8"))
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.horizontal, 18)
                    .padding(.top, 16)

                    // MARK: - Custom Event QR Selector & Creator
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Text("EVENT / PROGRAM QR TAG")
                                .font(.system(size: 10, weight: .black))
                                .foregroundColor(Color(hex: "64748B"))
                            Spacer()
                            Button(action: {
                                withAnimation(.spring(response: 0.3)) {
                                    showCustomEventInput.toggle()
                                }
                            }) {
                                HStack(spacing: 3) {
                                    Image(systemName: showCustomEventInput ? "minus.circle.fill" : "plus.circle.fill")
                                        .font(.system(size: 11))
                                    Text(showCustomEventInput ? "Hide" : "New Event QR")
                                        .font(.system(size: 11, weight: .bold))
                                }
                                .foregroundColor(.jciRoyalBlue)
                            }
                            .buttonStyle(.plain)
                        }

                        if showCustomEventInput {
                            HStack(spacing: 6) {
                                TextField("Enter event name (e.g. Natcon 2027)", text: $customEventInput)
                                    .font(.system(size: 12))
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 8)
                                    .background(Color(hex: "F8FAFC"))
                                    .cornerRadius(8)
                                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: "CBD5E1"), lineWidth: 1))

                                Button(action: applyCustomEvent) {
                                    Text("Create")
                                        .font(.system(size: 11, weight: .bold))
                                        .foregroundColor(.white)
                                        .padding(.horizontal, 12)
                                        .padding(.vertical, 8)
                                        .background(Color.jciRoyalBlue)
                                        .cornerRadius(8)
                                }
                                .buttonStyle(.plain)
                                .disabled(customEventInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                            }
                        }

                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                eventChip(label: "General Card", isSelected: activeEventName == nil) {
                                    selectedEventName = ""
                                }
                                ForEach(allEventOptions, id: \.self) { ev in
                                    eventChip(label: "🎟️ \(ev)", isSelected: selectedEventName == ev) {
                                        selectedEventName = ev
                                    }
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 18)

                    // MARK: - Live Push Status & Active Event Pill
                    HStack(spacing: 6) {
                        Circle()
                            .fill(Color(hex: "10B981"))
                            .frame(width: 7, height: 7)

                        if let ev = activeEventName {
                            Text("EVENT QR: \(ev.uppercased())")
                                .font(.system(size: 9.5, weight: .black))
                                .foregroundColor(Color(hex: "0369A1"))
                                .lineLimit(1)
                        } else {
                            Text("LIVE PUSH EXCHANGE ACTIVE")
                                .font(.system(size: 10, weight: .black))
                                .foregroundColor(Color(hex: "047857"))

                            if pushManager.totalExchangesCount > 0 {
                                Text("• \(pushManager.totalExchangesCount) EXCHANGED")
                                    .font(.system(size: 9, weight: .bold))
                                    .foregroundColor(Color(hex: "065F46"))
                            }
                        }
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(activeEventName != nil ? Color(hex: "E0F2FE") : Color(hex: "D1FAE5"))
                    .cornerRadius(12)

                    // MARK: - QR Code Surface
                    VStack(spacing: 8) {
                        if let qrImage = QrCodeGenerator.generateQrImage(from: exchangeUrl, size: CGSize(width: 480, height: 480)) {
                            Image(uiImage: qrImage)
                                .resizable()
                                .interpolation(.none)
                                .scaledToFit()
                                .frame(width: 190, height: 190)
                                .padding(12)
                                .background(Color.white)
                                .cornerRadius(16)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 16)
                                        .stroke(activeEventName != nil ? Color(hex: "0097D8") : Color(hex: "E2E8F0"), lineWidth: activeEventName != nil ? 2 : 1.5)
                                )
                                .shadow(color: Color.black.opacity(0.08), radius: 8, x: 0, y: 4)
                        } else {
                            ProgressView()
                                .progressViewStyle(CircularProgressViewStyle(tint: Color(hex: "0097D8")))
                                .frame(width: 190, height: 190)
                        }

                        Text(
                            activeEventName != nil
                                ? "Contacts scanned via this QR will be tagged under \"\(activeEventName!)\""
                                : "Scan with any camera to instantly exchange contacts with \(userName)"
                        )
                        .font(.system(size: 11.5, weight: activeEventName != nil ? .semibold : .regular))
                        .foregroundColor(activeEventName != nil ? Color(hex: "0369A1") : Color(hex: "475569"))
                        .multilineTextAlignment(.center)
                        .lineSpacing(2)
                        .padding(.horizontal, 16)
                    }

                    // MARK: - Share, Copy & Save Action Bar
                    HStack(spacing: 8) {
                        Button(action: {
                            UIPasteboard.general.string = exchangeUrl
                            let generator = UIImpactFeedbackGenerator(style: .medium)
                            generator.impactOccurred()
                            withAnimation { copiedToClipboard = true }
                            DispatchQueue.main.asyncAfter(deadline: .now() + 2.5) {
                                withAnimation { copiedToClipboard = false }
                            }
                        }) {
                            HStack(spacing: 4) {
                                Image(systemName: copiedToClipboard ? "checkmark" : "doc.on.doc")
                                    .font(.system(size: 11, weight: .bold))
                                Text(copiedToClipboard ? "Copied!" : "Copy Link")
                                    .font(.system(size: 11, weight: .semibold))
                            }
                            .foregroundColor(copiedToClipboard ? Color(hex: "047857") : Color.jciRoyalBlue)
                            .frame(maxWidth: .infinity)
                            .frame(height: 34)
                            .background(copiedToClipboard ? Color(hex: "D1FAE5") : Color.jciRoyalBlue.opacity(0.08))
                            .cornerRadius(8)
                        }
                        .buttonStyle(.plain)

                        if let shareUrl = URL(string: exchangeUrl) {
                            let shareMsg = activeEventName != nil
                                ? "Exchange contacts with \(userName) (\(chapterName)) at \(activeEventName!): \(exchangeUrl)"
                                : "Exchange contacts with \(userName) (President, \(chapterName)): \(exchangeUrl)"
                            ShareLink(
                                item: shareUrl,
                                subject: Text(activeEventName != nil ? "JCI Event QR • \(activeEventName!)" : "JCI Digital Business Card"),
                                message: Text(shareMsg)
                            ) {
                                HStack(spacing: 4) {
                                    Image(systemName: "square.and.arrow.up")
                                        .font(.system(size: 11, weight: .bold))
                                    Text("Share")
                                        .font(.system(size: 11, weight: .semibold))
                                }
                                .foregroundColor(Color(hex: "0097D8"))
                                .frame(maxWidth: .infinity)
                                .frame(height: 34)
                                .background(Color(hex: "0097D8").opacity(0.08))
                                .cornerRadius(8)
                            }
                        }

                        Button(action: { saveQrToPhotos() }) {
                            HStack(spacing: 4) {
                                Image(systemName: savedToPhotos ? "checkmark" : "arrow.down.to.line.compact")
                                    .font(.system(size: 11, weight: .bold))
                                Text(savedToPhotos ? "Saved!" : "Save QR")
                                    .font(.system(size: 11, weight: .semibold))
                            }
                            .foregroundColor(savedToPhotos ? Color(hex: "047857") : Color(hex: "475569"))
                            .frame(maxWidth: .infinity)
                            .frame(height: 34)
                            .background(savedToPhotos ? Color(hex: "D1FAE5") : Color(hex: "F1F5F9"))
                            .cornerRadius(8)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.horizontal, 18)

                    // MARK: - Testing & Safari Preview Row
                    HStack(spacing: 12) {
                        if let webUrl = URL(string: exchangeUrl) {
                            Link(destination: webUrl) {
                                HStack(spacing: 4) {
                                    Image(systemName: "safari")
                                        .font(.system(size: 11))
                                    Text("Preview Web Card")
                                        .font(.system(size: 11, weight: .semibold))
                                }
                                .foregroundColor(Color.jciSkyBlue)
                            }
                        }

                        Text("•")
                            .foregroundColor(Color(hex: "CBD5E1"))
                            .font(.system(size: 10))

                        Button(action: {
                            let generator = UINotificationFeedbackGenerator()
                            generator.notificationOccurred(.success)
                            pushManager.triggerTestAlert()
                            withAnimation { showTestNotificationSuccess = true }
                            DispatchQueue.main.asyncAfter(deadline: .now() + 3) {
                                withAnimation { showTestNotificationSuccess = false }
                            }
                        }) {
                            HStack(spacing: 4) {
                                Image(systemName: "bell.badge.fill")
                                    .font(.system(size: 11))
                                Text(showTestNotificationSuccess ? "Alert Fired! 🔔" : "Test Push Alert")
                                    .font(.system(size: 11, weight: .semibold))
                            }
                            .foregroundColor(showTestNotificationSuccess ? Color(hex: "047857") : Color(hex: "D97706"))
                        }
                        .buttonStyle(.plain)
                    }

                    Divider()
                        .padding(.horizontal, 18)

                    // MARK: - Primary Action Buttons
                    HStack(spacing: 12) {
                        Button(action: onDismiss) {
                            Text("Close")
                                .font(.system(size: 14, weight: .medium))
                                .foregroundColor(Color(hex: "0F172A"))
                                .frame(maxWidth: .infinity)
                                .frame(height: 44)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 10)
                                        .stroke(Color(hex: "CBD5E1"), lineWidth: 1)
                                )
                        }
                        .buttonStyle(.plain)

                        Button(action: onOpenFullScanner) {
                            HStack(spacing: 6) {
                                Image(systemName: "qrcode.viewfinder")
                                    .font(.system(size: 14, weight: .bold))
                                Text("Open Full Scanner")
                                    .font(.system(size: 14, weight: .bold))
                            }
                            .foregroundColor(.white)
                            .frame(maxWidth: .infinity)
                            .frame(height: 44)
                            .background(Color(hex: "0097D8"))
                            .cornerRadius(10)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.horizontal, 18)
                    .padding(.bottom, 16)
                }
            }
            .frame(maxWidth: 350, maxHeight: 650)
            .background(Color.white)
            .cornerRadius(22)
            .shadow(color: Color.black.opacity(0.25), radius: 20, x: 0, y: 10)
        }
        .onAppear {
            savedCustomEvents = UserDefaults.standard.stringArray(forKey: "custom_qr_events") ?? []
        }
    }

    private func eventChip(label: String, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .font(.system(size: 11, weight: isSelected ? .bold : .medium))
                .foregroundColor(isSelected ? .white : Color(hex: "334155"))
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(isSelected ? Color.jciRoyalBlue : Color(hex: "F1F5F9"))
                .cornerRadius(16)
        }
        .buttonStyle(.plain)
    }

    private func applyCustomEvent() {
        let trimmed = customEventInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        selectedEventName = trimmed
        if !savedCustomEvents.contains(where: { $0.caseInsensitiveCompare(trimmed) == .orderedSame }) {
            savedCustomEvents.insert(trimmed, at: 0)
            UserDefaults.standard.set(savedCustomEvents, forKey: "custom_qr_events")
        }
        customEventInput = ""
        withAnimation { showCustomEventInput = false }
    }

    private func saveQrToPhotos() {
        guard let qrImage = QrCodeGenerator.generateQrImage(from: exchangeUrl, size: CGSize(width: 600, height: 600)) else {
            return
        }

        let saver = QrImageSaver {
            DispatchQueue.main.async {
                let generator = UINotificationFeedbackGenerator()
                generator.notificationOccurred(.success)
                withAnimation { savedToPhotos = true }
                DispatchQueue.main.asyncAfter(deadline: .now() + 2.5) {
                    withAnimation { savedToPhotos = false }
                }
            }
        }
        saver.writeToPhotoAlbum(image: qrImage)
    }
}

// MARK: - Helper class for Photo Album export
class QrImageSaver: NSObject {
    private let onComplete: () -> Void

    init(onComplete: @escaping () -> Void) {
        self.onComplete = onComplete
        super.init()
    }

    func writeToPhotoAlbum(image: UIImage) {
        UIImageWriteToSavedPhotosAlbum(image, self, #selector(saveCompleted), nil)
    }

    @objc func saveCompleted(_ image: UIImage, didFinishSavingWithError error: Error?, contextInfo: UnsafeRawPointer) {
        onComplete()
    }
}
