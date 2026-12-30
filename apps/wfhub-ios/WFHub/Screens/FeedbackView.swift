import SwiftUI

struct FeedbackView: View {
  @Environment(\.dismiss) private var dismiss
  @Environment(\.dynamicTypeSize) private var dynamicTypeSize
  @State private var title = ""
  @State private var category = "bug"
  @State private var message = ""
  @State private var sending = false
  @State private var sent = false
  @State private var error: String?
  @FocusState private var focusedField: Field?

  private enum Field { case title, message }

  private let categories = [
    ("bug", "bugReport", "ladybug.fill"),
    ("suggestion", "suggestion", "lightbulb.fill"),
    ("other", "other", "ellipsis.bubble.fill")
  ]

  private var valid: Bool { feedbackIsValid(title: title, message: message) }

  var body: some View {
    ScrollView {
      VStack(alignment: .leading, spacing: 16) {
        Text(t("feedbackIntro"))
          .font(.subheadline).foregroundStyle(.secondary)
        categoryCards
        fields
        if let error { Text(t(error)).font(.subheadline).foregroundStyle(.red) }
        sendButton
      }
      .frame(maxWidth: 520)
      .padding(16)
      .frame(maxWidth: .infinity)
    }
    .scrollDismissesKeyboard(.interactively)
    .seasonalBackground()
    .navigationTitle(t("feedback"))
    .navigationBarTitleDisplayMode(.inline)
    .alert(t("feedbackThanks"), isPresented: $sent) {
      Button(t("ok")) { dismiss() }
    }
  }

  private var categoryCards: some View {
    let layout = dynamicTypeSize.isAccessibilitySize ? AnyLayout(VStackLayout(spacing: 8)) : AnyLayout(HStackLayout(spacing: 8))
    return layout {
      ForEach(categories, id: \.0) { value, label, icon in
        let selected = category == value
        Button {
          category = value
        } label: {
          VStack(spacing: 6) {
            Image(systemName: icon).font(.title2)
              .accessibilityHidden(true)
            Text(t(label)).font(.subheadline.weight(.semibold))
              .multilineTextAlignment(.center)
              .fixedSize(horizontal: false, vertical: true)
          }
          .padding(8)
          .frame(maxWidth: .infinity, minHeight: 76)
          .foregroundStyle(selected ? WFStyle.onGold : Color.primary)
          .background(selected ? WFStyle.gold : Color(uiColor: .secondarySystemBackground), in: .rect(cornerRadius: 12))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
      }
    }
    .accessibilityElement(children: .contain)
    .accessibilityLabel(t("category"))
  }

  private var fields: some View {
    WFCard {
      VStack(alignment: .leading, spacing: 10) {
        fieldHeader("title", text: title, limit: 120)
        TextField(t("feedbackTitlePlaceholder"), text: $title)
          .accessibilityLabel(t("title"))
          .accessibilityHint(t("characters3To120"))
          .focused($focusedField, equals: .title)
          .submitLabel(.next)
          .onSubmit { focusedField = .message }

        Divider()

        fieldHeader("message", text: message, limit: 4000)
        TextEditor(text: $message)
          .focused($focusedField, equals: .message)
          .scrollContentBackground(.hidden)
          .frame(minHeight: 150)
          .padding(.horizontal, -5)
          .accessibilityLabel(t("message"))
          .accessibilityHint(t("characters10To4000"))
      }
    }
  }

  private func fieldHeader(_ label: String, text: String, limit: Int) -> some View {
    let scalars = text.unicodeScalars
    let first = scalars.firstIndex { !$0.properties.isWhitespace }
    let last = scalars.lastIndex { !$0.properties.isWhitespace }
    let count = first.flatMap { start in last.map { scalars.distance(from: start, to: $0) + 1 } } ?? 0

    return HStack(alignment: .firstTextBaseline) {
      Text(t(label)).font(.subheadline.weight(.semibold))
      Spacer()
      Text("\(count)/\(limit)")
        .font(.caption.monospacedDigit())
        .foregroundStyle(count > limit ? Color.red : Color.secondary)
    }
    .accessibilityElement(children: .combine)
  }

  private var sendButton: some View {
    VStack(spacing: 8) {
      Button {
        Task { await submit() }
      } label: {
        Group {
          if sending {
            ProgressView().tint(WFStyle.onGold)
          } else {
            Label(t("sendFeedback"), systemImage: "paperplane.fill")
          }
        }
        .font(.headline)
        .foregroundStyle(WFStyle.onGold)
        .frame(maxWidth: .infinity)
        .padding(.vertical, 16)
        .background(WFStyle.gold, in: .rect(cornerRadius: 12))
      }
      .buttonStyle(.plain)
      .accessibilityLabel(t("sendFeedback"))
      .disabled(!valid || sending)
      .opacity(valid || sending ? 1 : 0.55)

      if !valid {
        VStack(spacing: 2) {
          Text("\(t("title")) · \(t("characters3To120"))")
          Text("\(t("message")) · \(t("characters10To4000"))")
        }
        .font(.caption)
        .foregroundStyle(.secondary)
        .multilineTextAlignment(.center)
      }
    }
  }

  private func submit() async {
    guard valid, !sending else { return }
    sending = true
    focusedField = nil
    error = nil
    defer { sending = false }
    do {
      let payload = feedbackRequest(title: title, category: category, message: message)
      var request = URLRequest(url: URL(string: payload.url)!)
      request.httpMethod = "POST"
      request.setValue("application/json", forHTTPHeaderField: "Content-Type")
      request.httpBody = Data(payload.body.utf8)
      let (_, response) = try await URLSession.shared.data(for: request)
      guard let http = response as? HTTPURLResponse else { throw URLError(.badServerResponse) }
      if let key = feedbackErrorKey(status: UInt16(http.statusCode)) {
        error = key
        return
      }
      sent = true
    } catch {
      self.error = "feedbackSendFailed"
    }
  }
}
