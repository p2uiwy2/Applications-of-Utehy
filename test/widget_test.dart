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

  test('parseSchedule parses both Week 19 and secondary Lịch tuần thứ 20 table', () async {
    SharedPreferences.setMockInitialValues({});
    final storage = await StorageService.init();
    final service = UtehyPortalService(storage: storage);

    const sampleHtml = '''
      <html><body>
        <select name="Tuan">
          <option value="19" selected="selected">Tuần 19 [Từ 28/12/2026 -- Đến 03/01/2027]</option>
          <option value="20">Tuần 20 [Từ 04/01/2027 -- Đến 10/01/2027]</option>
        </select>
        <table>
          <tr>
            <th>Thứ</th><th>Tiết</th><th>Ký hiệu</th><th>Tên môn</th>
            <th>Tên lớp học phần</th><th>Phòng học</th><th>Giảng viên</th>
          </tr>
          <tr>
            <td>Thứ 2</td><td>1-3</td><td>IT101</td><td>Lập trình Flutter</td>
            <td>12521W.1</td><td>A2-304</td><td>TS. Nguyễn B</td>
          </tr>
        </table>
        <h3>Lịch tuần thứ 20</h3>
        <table>
          <tr>
            <th>Thứ</th><th>Tiết</th><th>Ký hiệu</th><th>Tên môn</th>
            <th>Tên lớp học phần</th><th>Phòng học</th><th>Giảng viên</th>
          </tr>
          <tr>
            <td>Thứ 3</td><td>4-6</td><td>IT202</td><td>Cơ sở dữ liệu</td>
            <td>12521W.1</td><td>B1-201</td><td>ThS. Trần C</td>
          </tr>
        </table>
      </body></html>
    ''';

    final weeks = service.parseSchedule(sampleHtml);
    expect(weeks.length, 2);

    expect(weeks[0].weekNumber, 19);
    expect(weeks[0].dateRange, (DateTime(2026, 12, 28), DateTime(2027, 1, 3)));
    expect(weeks[0].rows.length, 1);
    expect(weeks[0].rows.first.subjectName, 'Lập trình Flutter');
    expect(weeks[0].rows.first.subjectCode, 'IT101');
    expect(weeks[0].rows.first.specificDate, '28/12/2026');

    expect(weeks[1].weekNumber, 20);
    expect(weeks[1].dateRange, (DateTime(2027, 1, 4), DateTime(2027, 1, 10)));
    expect(weeks[1].rows.length, 1);
    expect(weeks[1].rows.first.subjectName, 'Cơ sở dữ liệu');
    expect(weeks[1].rows.first.subjectCode, 'IT202');
    expect(weeks[1].rows.first.specificDate, '05/01/2027');
    expect(
      weeks[1].rows.first.occursOnDate(DateTime(2027, 1, 5), weekNumber: 20),
      isTrue,
    );

    service.dispose();
  });
}
