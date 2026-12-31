import 'dart:convert';
import 'dart:typed_data';
import '../models/models.dart';

enum AiStudyMode { quiz, flashcard, summary }

/// Pure on-device study generator that works strictly on real user input
/// (no hardcoded sample exams, quizzes, or flashcards).
class AiStudyService {
  const AiStudyService._();

  /// Decodes plain text from `.txt` or extracts uncompressed printable text
  /// from `.pdf` bytes. Never returns fake placeholder content.
  static String extractTextFromBytes({
    required String fileName,
    required Uint8List bytes,
  }) {
    final lower = fileName.toLowerCase();
    if (lower.endsWith('.txt')) {
      return utf8.decode(bytes, allowMalformed: true).trim();
    }
    if (lower.endsWith('.pdf')) {
      return _extractReadablePdfStrings(bytes);
    }
    return '';
  }

  /// Best-effort extraction of text literals inside PDF parentheses `(...)`
  /// when the PDF contains uncompressed text streams. If empty (scanned/compressed),
  /// caller prompts the user to paste the text content directly.
  static String _extractReadablePdfStrings(Uint8List bytes) {
    final latin = latin1.decode(bytes, allowInvalid: true);
    final matches = RegExp(r'\(([^()\\]{4,})\)').allMatches(latin);
    final buffer = <String>[];
    for (final m in matches) {
      final candidate = (m.group(1) ?? '').trim();
      final readable = candidate.replaceAll(RegExp(r'[^\x20-\x7EÀ-ỹ]'), '').trim();
      if (readable.length >= 6 && RegExp(r'[A-Za-zÀ-ỹ]{2,}').hasMatch(readable)) {
        buffer.add(readable);
      }
      if (buffer.length > 200) break;
    }
    return buffer.join(' ').replaceAll(RegExp(r'\s+'), ' ').trim();
  }

  static List<String> _splitSentences(String raw) {
    return raw
        .split(RegExp(r'[.\n!?;]+'))
        .map((s) => s.replaceAll(RegExp(r'\s+'), ' ').trim())
        .where((s) => s.length >= 12)
        .toList();
  }

  static List<String> _extractKeywords(String sentence) {
    return sentence
        .split(RegExp(r'[\s,():"\[\]{}]+'))
        .map((w) => w.trim())
        .where((w) => w.length >= 4 && !RegExp(r'^\d+$').hasMatch(w))
        .toList();
  }

  /// Generates real fill-in-the-blank / comprehension multiple-choice questions
  /// strictly from the supplied lesson text.
  static List<QuizQuestion> generateQuiz(String rawText) {
    final sentences = _splitSentences(rawText);
    if (sentences.isEmpty) return [];

    // Pool of candidate keywords from the user's own text for distractors
    final wordPool = <String>{};
    for (final s in sentences) {
      wordPool.addAll(_extractKeywords(s));
    }
    final poolList = wordPool.toList();

    final questions = <QuizQuestion>[];
    final targetSentences = sentences.take(8).toList();

    for (var i = 0; i < targetSentences.length; i++) {
      final s = targetSentences[i];
      final kws = _extractKeywords(s);
      if (kws.isEmpty) continue;

      // Pick a prominent keyword (near middle/longer word) from the sentence
      final answer = kws.reduce((a, b) => a.length >= b.length ? a : b);
      final masked = s.replaceFirst(answer, '_______');

      final distractors = poolList
          .where((w) => w.toLowerCase() != answer.toLowerCase())
          .take(3)
          .toList();

      final options = <String>[answer, ...distractors];
      // Deterministic rotation so correct answer isn't always option A
      final shift = i % options.length;
      final rotated = <String>[
        ...options.sublist(shift),
        ...options.sublist(0, shift),
      ];
      final correctIdx = rotated.indexOf(answer);

      questions.add(
        QuizQuestion(
          question: masked == s
              ? 'Nội dung nào đúng với ý chính thứ ${i + 1} trong tài liệu?'
              : 'Điền từ còn thiếu vào câu sau:\n"$masked"',
          options: rotated,
          correctIndex: correctIdx,
          sourceSentence: s,
        ),
      );
    }

    return questions;
  }

  /// Generates flashcards strictly from the user's supplied text.
  static List<FlashcardItem> generateFlashcards(String rawText) {
    final lines = rawText
        .split('\n')
        .map((e) => e.trim())
        .where((e) => e.length >= 6)
        .toList();

    final cards = <FlashcardItem>[];
    // Support "Term: Definition" / "Term - Definition" pairs first
    for (final line in lines) {
      final m = RegExp(r'^([^:\-–]{2,50})[:\-–]\s*(.{6,})$').firstMatch(line);
      if (m != null) {
        cards.add(
          FlashcardItem(
            front: m.group(1)!.trim(),
            back: m.group(2)!.trim(),
          ),
        );
      }
      if (cards.length >= 12) return cards;
    }

    if (cards.isNotEmpty) return cards;

    // Fallback: derive cards directly from sentences in the user's lesson text
    final sentences = _splitSentences(rawText);
    for (var i = 0; i < sentences.length && cards.length < 10; i++) {
      final s = sentences[i];
      final kws = _extractKeywords(s);
      final cue = kws.isNotEmpty ? kws.take(3).join(' ') : 'Ý chính #${i + 1}';
      cards.add(
        FlashcardItem(
          front: 'Khái niệm / Ý chính #${i + 1}\n($cue)',
          back: s,
        ),
      );
    }
    return cards;
  }

  /// Produces concise bullet-point summary directly from the supplied text.
  static List<String> generateSummary(String rawText) {
    final sentences = _splitSentences(rawText);
    if (sentences.isEmpty) {
      final trimmed = rawText.trim();
      return trimmed.isEmpty ? [] : [trimmed];
    }
    return sentences.take(8).toList();
  }
}
