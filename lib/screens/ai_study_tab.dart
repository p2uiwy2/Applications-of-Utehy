import 'package:file_picker/file_picker.dart';
import 'package:material_ui/material_ui.dart';
import '../models/models.dart';
import '../services/ai_study_service.dart';
import '../theme/attio_theme.dart';
import '../widgets/common_sheets.dart';

/// AI Study tab with ZERO hardcoded mock exams or sample flashcards.
/// Output is generated strictly from user-selected `.txt`/`.pdf` or pasted text.
class AiStudyTab extends StatelessWidget {
  const AiStudyTab({super.key, required this.colors});

  final AttioColors colors;

  @override
  Widget build(BuildContext context) {
    final tools = <(String, String, IconData, Color, AiStudyMode)>[
      (
        'Tạo đề trắc nghiệm tự động',
        'Tạo đề',
        Icons.auto_awesome_rounded,
        AttioColors.purple,
        AiStudyMode.quiz,
      ),
      (
        'Flashcard ôn tập ngắt quãng',
        'Tạo Flashcard',
        Icons.style_rounded,
        AttioColors.blue,
        AiStudyMode.flashcard,
      ),
      (
        'Tóm tắt slide bài giảng',
        'Tóm tắt ngay',
        Icons.description_rounded,
        AttioColors.orange,
        AiStudyMode.summary,
      ),
    ];

    return ListView(
      padding: EdgeInsets.fromLTRB(
        18,
        MediaQuery.of(context).padding.top + 20,
        18,
        118,
      ),
      children: [
        Text(
          'Học tập AI',
          style: TextStyle(
            fontSize: 26,
            fontWeight: FontWeight.w800,
            color: colors.ink,
          ),
        ),
        const SizedBox(height: 5),
        Text(
          'Trợ lý luyện đề và tóm tắt bài giảng trực tiếp từ tài liệu của bạn.',
          style: TextStyle(fontSize: 14, color: colors.muted),
        ),
        AttioSectionLabel(text: 'Công cụ nhanh', colors: colors),
        AttioCard(
          colors: colors,
          child: Column(
            children: List.generate(tools.length, (i) {
              final (label, actionLabel, icon, iconBg, mode) = tools[i];
              return Column(
                children: [
                  if (i > 0) AttioHairlineDivider(colors: colors, indent: 56),
                  InkWell(
                    onTap: () => _openToolSheet(
                      context: context,
                      title: label,
                      actionLabel: actionLabel,
                      icon: icon,
                      accent: iconBg,
                      mode: mode,
                    ),
                    child: Padding(
                      padding: const EdgeInsets.all(14),
                      child: Row(
                        children: [
                          AttioSquircleIcon(
                            icon: icon,
                            bgColor: iconBg,
                            size: 30,
                            iconSize: 16,
                            radius: 8,
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: Text(
                              label,
                              style: TextStyle(
                                fontSize: 15,
                                color: colors.ink,
                              ),
                            ),
                          ),
                          Icon(
                            Icons.chevron_right_rounded,
                            size: 18,
                            color: colors.subtle,
                          ),
                        ],
                      ),
                    ),
                  ),
                ],
              );
            }),
          ),
        ),
        const SizedBox(height: 16),
        AttioCard(
          colors: colors,
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 26),
          child: Column(
            children: [
              Icon(
                Icons.upload_file_rounded,
                size: 32,
                color: colors.subtle,
              ),
              const SizedBox(height: 10),
              Text(
                'Chưa có đề thi hoặc flashcard nào.\nChọn một công cụ phía trên, tải file (.txt / .pdf) hoặc dán nội dung bài học để tạo ngay.',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 13.5, color: colors.muted, height: 1.45),
              ),
            ],
          ),
        ),
      ],
    );
  }

  void _openToolSheet({
    required BuildContext context,
    required String title,
    required String actionLabel,
    required IconData icon,
    required Color accent,
    required AiStudyMode mode,
  }) {
    showAttioBottomSheet<void>(
      context: context,
      colors: colors,
      builder: (_) => _AiStudyToolSheet(
        colors: colors,
        title: title,
        actionLabel: actionLabel,
        icon: icon,
        accent: accent,
        mode: mode,
      ),
    );
  }
}

class _AiStudyToolSheet extends StatefulWidget {
  const _AiStudyToolSheet({
    required this.colors,
    required this.title,
    required this.actionLabel,
    required this.icon,
    required this.accent,
    required this.mode,
  });

  final AttioColors colors;
  final String title;
  final String actionLabel;
  final IconData icon;
  final Color accent;
  final AiStudyMode mode;

  @override
  State<_AiStudyToolSheet> createState() => _AiStudyToolSheetState();
}

class _AiStudyToolSheetState extends State<_AiStudyToolSheet> {
  final _inputCtrl = TextEditingController();
  String _attachedFileName = '';
  String? _statusNote;

  List<QuizQuestion> _quiz = const [];
  final Map<int, int> _selectedAnswers = {};

  List<FlashcardItem> _flashcards = const [];
  final Set<int> _flippedCards = {};

  List<String> _summaryBullets = const [];

  @override
  void dispose() {
    _inputCtrl.dispose();
    super.dispose();
  }

  bool get _canRun =>
      _inputCtrl.text.trim().isNotEmpty || _attachedFileName.isNotEmpty;

  Future<void> _pickFile() async {
    try {
      final file = await FilePicker.pickFile(
        type: FileType.custom,
        allowedExtensions: ['txt', 'pdf'],
      );
      if (file == null) return;
      final bytes = await file.readAsBytes();
      final extracted = AiStudyService.extractTextFromBytes(
        fileName: file.name,
        bytes: bytes,
      );

      if (!mounted) return;
      setState(() {
        _attachedFileName = file.name;
        if (extracted.isNotEmpty) {
          _inputCtrl.text =
              extracted.length > 6000 ? extracted.substring(0, 6000) : extracted;
          _statusNote = 'Đã trích xuất nội dung từ ${file.name}.';
        } else {
          _statusNote =
              'Đã nhận file ${file.name}. File PDF dạng ảnh/nén chưa có văn bản trực tiếp — vui lòng dán nội dung từ file vào ô bên dưới.';
        }
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _statusNote = 'Không đọc được file: $e';
      });
    }
  }

  void _run() {
    final raw = _inputCtrl.text.trim();
    if (raw.isEmpty) {
      setState(() {
        _quiz = const [];
        _flashcards = const [];
        _summaryBullets = const [];
        _statusNote =
            'Chưa có văn bản bài học để xử lý. Hãy dán nội dung từ file $_attachedFileName vào ô bên trên.';
      });
      return;
    }

    setState(() {
      _statusNote = null;
      _selectedAnswers.clear();
      _flippedCards.clear();
      switch (widget.mode) {
        case AiStudyMode.quiz:
          _quiz = AiStudyService.generateQuiz(raw);
          if (_quiz.isEmpty) {
            _statusNote =
                'Nội dung quá ngắn để tạo câu hỏi. Vui lòng nhập thêm vài câu bài học.';
          }
          break;
        case AiStudyMode.flashcard:
          _flashcards = AiStudyService.generateFlashcards(raw);
          if (_flashcards.isEmpty) {
            _statusNote =
                'Nội dung quá ngắn để tạo flashcard. Vui lòng nhập thêm nội dung.';
          }
          break;
        case AiStudyMode.summary:
          _summaryBullets = AiStudyService.generateSummary(raw);
          break;
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    final c = widget.colors;
    return Column(
      mainAxisSize: MainAxisSize.min,
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          children: [
            AttioSquircleIcon(
              icon: widget.icon,
              bgColor: widget.accent,
              size: 36,
              iconSize: 20,
              radius: 10,
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    widget.title,
                    style: TextStyle(
                      fontSize: 17,
                      fontWeight: FontWeight.w700,
                      color: c.ink,
                    ),
                  ),
                  Text(
                    'Chọn file (.txt / .pdf) hoặc dán nội dung bài học',
                    style: TextStyle(fontSize: 12, color: c.muted),
                  ),
                ],
              ),
            ),
            InkWell(
              onTap: () => Navigator.of(context).pop(),
              borderRadius: BorderRadius.circular(18),
              child: Container(
                width: 32,
                height: 32,
                decoration: BoxDecoration(
                  color: c.pillBg,
                  shape: BoxShape.circle,
                ),
                alignment: Alignment.center,
                child: Icon(Icons.close_rounded, size: 16, color: c.muted),
              ),
            ),
          ],
        ),
        const SizedBox(height: 14),
        AttioCard(
          colors: c,
          radius: 14,
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 14),
          child: Row(
            children: [
              Icon(
                _attachedFileName.isEmpty
                    ? Icons.description_outlined
                    : Icons.check_circle_rounded,
                size: 22,
                color: _attachedFileName.isEmpty ? c.subtle : AttioColors.teal,
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  _attachedFileName.isEmpty
                      ? 'Chưa đính kèm tài liệu (.txt / .pdf)'
                      : 'Đã đính kèm: $_attachedFileName',
                  style: TextStyle(fontSize: 13, color: c.muted),
                ),
              ),
              TextButton(
                onPressed: _pickFile,
                style: TextButton.styleFrom(
                  padding: const EdgeInsets.symmetric(horizontal: 10),
                  minimumSize: Size.zero,
                  tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                ),
                child: const Text(
                  'Chọn file',
                  style: TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w700,
                    color: AttioColors.blue,
                  ),
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 10),
        TextField(
          controller: _inputCtrl,
          minLines: 4,
          maxLines: 7,
          onChanged: (_) => setState(() {}),
          style: TextStyle(fontSize: 13.5, color: c.ink),
          decoration: InputDecoration(
            hintText: 'Dán nội dung bài học / slide tại đây...',
            hintStyle: TextStyle(color: c.subtle, fontSize: 13.5),
            filled: true,
            fillColor: c.surface,
            contentPadding: const EdgeInsets.all(14),
            border: OutlineInputBorder(
              borderRadius: BorderRadius.circular(14),
              borderSide: BorderSide(color: c.border),
            ),
            enabledBorder: OutlineInputBorder(
              borderRadius: BorderRadius.circular(14),
              borderSide: BorderSide(color: c.border),
            ),
            focusedBorder: OutlineInputBorder(
              borderRadius: BorderRadius.circular(14),
              borderSide: BorderSide(color: widget.accent),
            ),
          ),
        ),
        const SizedBox(height: 12),
        ElevatedButton(
          onPressed: _canRun ? _run : null,
          style: ElevatedButton.styleFrom(
            backgroundColor: widget.accent,
            disabledBackgroundColor: widget.accent.withValues(alpha: 0.35),
            foregroundColor: Colors.white,
            disabledForegroundColor: Colors.white.withValues(alpha: 0.7),
            elevation: 0,
            padding: const EdgeInsets.symmetric(vertical: 13),
            shape: RoundedRectangleBorder(
              borderRadius: BorderRadius.circular(14),
            ),
          ),
          child: Text(
            widget.actionLabel,
            style: const TextStyle(fontSize: 14.5, fontWeight: FontWeight.w700),
          ),
        ),
        if (_statusNote != null) ...[
          const SizedBox(height: 10),
          AttioCard(
            colors: c,
            radius: 12,
            padding: const EdgeInsets.all(12),
            child: Text(
              _statusNote!,
              style: TextStyle(fontSize: 13, color: c.muted, height: 1.4),
            ),
          ),
        ],
        if (_quiz.isNotEmpty) ...[
          const SizedBox(height: 14),
          ...List.generate(_quiz.length, (i) {
            final q = _quiz[i];
            final picked = _selectedAnswers[i];
            return Padding(
              padding: const EdgeInsets.only(bottom: 10),
              child: AttioCard(
                colors: c,
                radius: 14,
                padding: const EdgeInsets.all(14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'Câu ${i + 1}: ${q.question}',
                      style: TextStyle(
                        fontSize: 13.5,
                        fontWeight: FontWeight.w700,
                        color: c.ink,
                        height: 1.35,
                      ),
                    ),
                    const SizedBox(height: 8),
                    ...List.generate(q.options.length, (oi) {
                      final isPicked = picked == oi;
                      final isCorrect = oi == q.correctIndex;
                      Color bg = c.bg;
                      Color borderCol = c.border;
                      if (picked != null) {
                        if (isCorrect) {
                          bg = c.softTeal;
                          borderCol = AttioColors.teal;
                        } else if (isPicked && !isCorrect) {
                          bg = c.softRed;
                          borderCol = AttioColors.examRed;
                        }
                      }
                      return Padding(
                        padding: const EdgeInsets.only(bottom: 6),
                        child: InkWell(
                          borderRadius: BorderRadius.circular(10),
                          onTap: () => setState(() => _selectedAnswers[i] = oi),
                          child: Container(
                            width: double.infinity,
                            padding: const EdgeInsets.symmetric(
                              horizontal: 12,
                              vertical: 9,
                            ),
                            decoration: BoxDecoration(
                              color: bg,
                              borderRadius: BorderRadius.circular(10),
                              border: Border.all(color: borderCol),
                            ),
                            child: Text(
                              '${String.fromCharCode(65 + oi)}. ${q.options[oi]}',
                              style: TextStyle(fontSize: 13, color: c.ink),
                            ),
                          ),
                        ),
                      );
                    }),
                  ],
                ),
              ),
            );
          }),
        ],
        if (_flashcards.isNotEmpty) ...[
          const SizedBox(height: 14),
          ...List.generate(_flashcards.length, (i) {
            final card = _flashcards[i];
            final flipped = _flippedCards.contains(i);
            return Padding(
              padding: const EdgeInsets.only(bottom: 10),
              child: InkWell(
                borderRadius: BorderRadius.circular(14),
                onTap: () => setState(() {
                  if (flipped) {
                    _flippedCards.remove(i);
                  } else {
                    _flippedCards.add(i);
                  }
                }),
                child: AttioCard(
                  colors: c,
                  radius: 14,
                  fillColor: flipped ? c.softBlue : c.surface,
                  borderColor: flipped ? AttioColors.blue : c.border,
                  padding: const EdgeInsets.all(14),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        children: [
                          Text(
                            flipped ? 'ĐÁP ÁN · THẺ ${i + 1}' : 'MẶT TRƯỚC · THẺ ${i + 1}',
                            style: TextStyle(
                              fontSize: 10.5,
                              fontWeight: FontWeight.w700,
                              color: flipped ? AttioColors.blue : c.subtle,
                            ),
                          ),
                          const Spacer(),
                          Text(
                            'Chạm để lật',
                            style: TextStyle(fontSize: 11, color: c.subtle),
                          ),
                        ],
                      ),
                      const SizedBox(height: 6),
                      Text(
                        flipped ? card.back : card.front,
                        style: TextStyle(
                          fontSize: 14,
                          fontWeight:
                              flipped ? FontWeight.w500 : FontWeight.w700,
                          color: c.ink,
                          height: 1.4,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            );
          }),
        ],
        if (_summaryBullets.isNotEmpty) ...[
          const SizedBox(height: 14),
          AttioCard(
            colors: c,
            radius: 14,
            padding: const EdgeInsets.all(14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: List.generate(
                _summaryBullets.length,
                (i) => Padding(
                  padding: const EdgeInsets.only(bottom: 8),
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        '• ',
                        style: TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w800,
                          color: widget.accent,
                        ),
                      ),
                      Expanded(
                        child: Text(
                          _summaryBullets[i],
                          style: TextStyle(
                            fontSize: 13.5,
                            color: c.ink,
                            height: 1.4,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ],
      ],
    );
  }
}
