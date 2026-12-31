import 'package:flutter_test/flutter_test.dart';
import 'package:utehy_app/services/ai_study_service.dart';
import 'package:utehy_app/services/storage_service.dart';
import 'package:utehy_app/services/utehy_portal_service.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  test('parseProfile extracts student info accurately', () async {
    SharedPreferences.setMockInitialValues({});
    final storage = await StorageService.init();
    final service = UtehyPortalService(storage: storage);

    const sampleHtml = '''
      <html><body>
        <table>
          <tr><th>Họ và tên</th><td>Nguyễn Văn A</td></tr>
          <tr><th>Mã sinh viên</th><td>12521001</td></tr>
          <tr><th>Lớp hành chính</th><td>12521W.1</td></tr>
          <tr><th>Chức vụ</th><td>Lớp trưởng</td></tr>
        </table>
      </body></html>
    ''';

    final profile = service.parseProfile(sampleHtml);
    expect(profile.fullName, 'Nguyễn Văn A');
    expect(profile.studentId, '12521001');
    expect(profile.classCode, '12521W.1');
    expect(profile.role, 'Lớp trưởng');
    service.dispose();
  });

  test('parseGrades detects evaluation links', () async {
    SharedPreferences.setMockInitialValues({});
    final storage = await StorageService.init();
    final service = UtehyPortalService(storage: storage);

    const sampleHtml = '''
      <html><body>
        <p>Mã sinh viên: 12521001</p>
        <table>
          <tr>
            <th>STT</th><th>Kỳ</th><th>Tên học phần</th><th>Số TC</th>
            <th>Điểm thành phần</th><th>Điểm thi</th><th>TBCHP</th><th>Điểm chữ</th>
          </tr>
          <tr>
            <td>1</td><td>1</td><td>Lập trình di động</td><td>3</td>
            <td>8.0</td><td>-</td><td>-</td><td>-</td>
            <td><a href="/KhaoSat/DanhGia?id=42">Đánh giá học phần</a></td>
          </tr>
        </table>
      </body></html>
    ''';

    final data = service.parseGrades(sampleHtml);
    expect(data.items.length, 1);
    expect(data.items.first.requiresEvaluation, isTrue);
    expect(
      data.items.first.evaluationUrl,
      'https://qldaotao.utehy.edu.vn/KhaoSat/DanhGia?id=42',
    );
    service.dispose();
  });

  test('AiStudyService returns empty list when input is empty', () {
    expect(AiStudyService.generateQuiz('   '), isEmpty);
    expect(AiStudyService.generateFlashcards(''), isEmpty);
    expect(AiStudyService.generateSummary(''), isEmpty);
  });
}
