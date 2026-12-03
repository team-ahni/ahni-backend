# Domain Map

AHNI connects student academic records to decisions about the next semester.

- Academic records: courses, credits, grades, GPA, RPL, retakes.
- Graduation: entry-year and department-specific required courses and credit thresholds.
- Scholarship: GPA, credit, and warning criteria.
- Timetable: lectures, conflict detection, custom start times, alarms.
- Identity: a student profile belongs to one Supabase user ID. A recreated account reclaims its profile only through an administrator-approved relink request, never by email alone ([student relink API](../api/student-relink.md)).

시간표 기본 기능은 기존 과목에 교수·연도·학기·분반별 개설 강의와 요일별
수업 시간을 연결합니다. 학생별 학기 시간표는 강의 등록 행의 집합이며,
동일 강의 중복과 같은 요일의 겹치는 시간을 거부합니다. 맞닿는 시간은
허용합니다. 등록·변경·삭제는 학생 행 잠금으로 직렬화하며 본인 데이터만
조작합니다. 개인 시간 변경·알림은 후속 범위입니다. [시간표 API](../api/timetable.md).
- Recommendations: prerequisite flow, graduation urgency, professor preference.

When a rule is implemented, document the invariant and add a unit test beside it. Criteria data is configuration; calculation results are derived state.

- `student`: local profile linked to a Supabase user ID, including self-reported enrollment state.
- `student_major`: exactly one active primary major and at most one active double major and minor per student. "Multiple majors" is the product umbrella for double-major and minor assignments, not a stored major type.
- `department`: academic department referenced by student and later course data.
- `course`: active catalog entry with a globally unique uppercase code, normalized name, exact decimal credit, broad category, and optional administrative department. Shared major, general-education and elective courses may omit the department. Recognition belongs to annual curriculum connections, not this administrative affiliation.
- `curriculum`/`curriculum_course`: versioned department/year sources and annual links to the shared catalog. Student registration uses only published links for the selected academic year, including explicitly linked inactive historical courses. Recommended terms are advisory. Linked course category/department are protected; grade updates without a year change do not require a currently published curriculum. See [적용 가이드](../development/yearly-curriculum.md).
- `student_grade`: one student course attempt identified by academic year and term. A student may correct or delete only their own manually managed attempt; the associated course does not change during an update. Credit and grade point remain attempt snapshots, and RPL has no grade code or grade point and is excluded from GPA calculations.
- `graduation_requirement`: a department, admission-year, and major-type policy row containing minimum total, department, and general-education credit thresholds plus an official source title and optional source URL. The department threshold applies to the row's major type, so primary, double-major, and minor requirements remain independent. It is policy data for later graduation analysis, not a calculated result.
- `required_course`: a graduation-requirement-specific relation to the shared course catalog, classified as major foundation, major required, or general required. Active assignments are unique; reclassification uses soft deletion.
- Policy edits replace thresholds, source and the complete assignment set atomically. Previously assigned inactive courses may be retained, but inactive courses cannot be newly assigned. `/api/v1/admin/graduation-requirements/{requirementEntityId}/impact` returns a read-only count of distinct non-deleted students with a matching active department/year/major relation, regardless of enrollment status. It exposes no student list and is advisory at lookup time.
- Administrators manage courses through `/api/v1/admin/courses`. Deactivation hides a course from the general active catalog without deleting its grades or required-course assignments; an explicit published annual curriculum may still offer it for historical grade entry. Existing grade credit snapshots remain unchanged by catalog edits. Active required-course assignments and annual curriculum links protect their course's department and compatible category. Codes remain globally unique even when inactive.
- Graduation-requirement lookup evaluates every active student major independently using an exact department, admission-year, and major-type policy. Results are ordered primary, double major, then minor; missing policy data is an explicit error rather than an implicit fallback.
- Graduation credit progress applies the same effective-attempt and completion rules as GPA summaries before filtering. Total credit includes each effective completed attempt once; department credit includes completed `MAJOR` courses linked as major foundation/required/elective in a published curriculum matching the policy department and the attempt's academic year. Missing or draft links never fall back to administrative affiliation or another year. General credit includes completed `GENERAL_EDUCATION` courses. Shared courses may appear in each independent major progress view, but those totals must not be added together as an approved double-counting policy. Remaining credit is clamped to zero; this result alone is not a final graduation-eligibility decision.
- Required-course progress matches catalog entity IDs against effective completed attempts. Passing grades, P, and RPL count; F, NP, and replaced attempts do not. A failed retake replaces the earlier pass. `requirementsMet` requires every credit threshold and active required-course assignment to be satisfied; it is guidance, not official certification.
- `scholarship_criteria`: administrator-managed policy rows keyed by department, admission year, and scholarship name with minimum cumulative GPA, minimum completed credits, and maximum academic-warning count. `/api/v1/scholarship-eligibility` evaluates the authenticated student's primary-major department and admission year on every request and stores no result. GPA and completed credits reuse the GPA summary rules. A warning is a `FIRST` or `SECOND` term whose GPA, including attempts later replaced by a retake, is below 1.70; summer, winter, and terms without GPA credits never warn. Each result reports GPA, credit, and warning shortfalls and is guidance only. See [Scholarship Eligibility Design](../superpowers/specs/2026-10-14-scholarship-eligibility-design.md).
- `inquiry`: authenticated students can create inquiries and read only their own inquiry list/detail. Students may update their own unanswered inquiries, and may soft-delete their own inquiries from student-facing views. Student-facing status values are `SUBMITTED`, `IN_REVIEW`, `ANSWERED`, and `CLOSED`; answers stay null until an administrator answers through `/api/v1/admin/inquiries`. Administrators may set or clear one active administrator as the inquiry assignee; the assignee is a label and does not restrict who may answer.
- `inquiry_attachment`: up to three JPG, PNG, or PDF files of at most 5 MiB per inquiry, stored in the private Supabase Storage bucket `inquiry-attachments` under a server-generated key. Students add or delete attachments only on their own unanswered inquiries; administrators can read attachments of every inquiry, including soft-deleted ones. Downloads go through the API as `attachment`. See [Inquiry Attachment Design](../superpowers/specs/2026-10-17-inquiry-attachment-design.md).
- `notice`: active administrators create plain-text drafts, edit them, and set their visibility. The server records the original author name and creation time. Published notices are visible to authenticated students with an active profile. Deletion records `deleted_at` and hides the notice from both lists. Updates and deletions require the version returned by the API.
- `admin`: administrator profile linked to a Supabase user ID for management functions. A valid JWT alone does not grant management access; the token subject must match an active administrator profile.
- `allowed_signup_email_domain`: exact school domains accepted by the Supabase before-user-created hook.

Course category describes the broad academic area (`MAJOR`, `GENERAL_EDUCATION`, or `ELECTIVE`). It does not say whether a course is required for graduation. The graduation-requirement relation owns required-course classification because that rule varies by department and admission year. Student grades, graduation analysis, and course guidance must reference the shared course catalog instead of duplicating course code or name. The grade attempt preserves submitted credit and grade point as historical snapshots.

Grade history records attempts, deterministic grade-point conversion, and an explicit link from a retake to the earlier attempt it replaces. Replacement must not be inferred from the legacy `is_retake` marker alone. GPA aggregation excludes explicitly replaced attempts, uses stored credit and grade-point snapshots, includes RPL and `P` in completed credits, excludes RPL, `P`, and `NP` from GPA, and includes `F` credit in the GPA denominator. The complete approved policy is recorded in [Grade Retake and GPA Policy Design](../superpowers/specs/2026-09-20-grade-retake-gpa-policy-design.md).

Manual grade deletion is a hard delete because no audit-retention requirement has been approved. Introducing OCR provenance or an audit history requires a separate persistence decision rather than overloading the current attempt row.

Grade simulation adds 1–50 expected course-category/credit/grade-code inputs to the authenticated student's effective history. It shares the summary calculator, preserves original weighted totals until final rounding, and returns current and projected summaries without changing grade rows. Expected retakes/RPL and target-GPA solving remain out of scope. See [Grade simulation API](../api/grade-simulation.md).

Course recommendation is read-only guidance for a regular term. It ranks unfinished graduation-required, overdue, and currently recommended curriculum courses plus retake candidates (C+ or below, F, NP; a course already retaken only after an F or NP) per active major, restricted to offered lectures when that term has lecture data. See [Course recommendation API](../api/course-recommendation.md).

Supabase email confirmation is the signup gate. `PENDING` describes a Supabase user before email confirmation and is not a persisted student account status. The backend creates a student profile only from an authenticated JWT and derives ownership from its subject and email claims.

Email confirmation proves control of an allowed address, not current enrollment. Enrollment status is initially self-reported and may influence academic guidance and notification policy. Do not introduce certificate upload, administrator approval, or external enrollment verification without a new approved decision.

성적 신규 등록은 선택한 수강연도·학기의 개설 강의에 연결된 과목을 사용합니다. 연도나 학기를 변경할 때도 해당 개설 여부를 확인하며, 기존 학기를 유지한 수정은 개설 자료 삭제와 무관하게 허용합니다. 졸업요건의 교과과정 인정 규칙은 별도로 유지합니다. 개설 강의가 없는 과거 학기의 수동 입력은 지원되지 않습니다.

공지 본문은 기존 `body`(검색·미리보기·구버전 앱용 평문)와 선택적 `body_json`(Tiptap 문서)을 함께 보존합니다. 본문 사진은 `notice_image`에 공지·비공개 Storage 키·형식·크기·삭제 시각을 저장합니다. 실제 파일 경로나 외부 URL은 본문/API에 노출하지 않습니다. [본문 사진 운영](../development/notice-rich-content.md)을 참고하세요.

주전공 HWP 기준 23개 정책은 [입력 기록](../development/primary-graduation-policies.md)에 따릅니다. 25학번부터 전공 65와 전공기초 15를 별도로 저장·계산합니다. 선택·대체 규칙이 자동화되지 않은 입력 정책은 evaluationComplete=false이며 전체 충족을 확정하지 않습니다.

핵심교양은 승인된 주전공 HWP 정책의 지정 6과목 택4 또는 GED 서로 다른 4영역·12학점을 본인 유효 성적으로 판정합니다. 소융 24학번부터 GED2·3·5·6을 적용합니다. A/B 부분 실적은 합산하지 않으며 폐지 과목의 기존 이수도 인정합니다. 핵심교양 충족과 전체 판정 가능 여부는 독립적입니다. [상세 규칙](../development/primary-graduation-policies.md#핵심교양-자동-판정-2026-11-30).

2026-12-01 검토된 주전공 규칙은 영어 택1, 프로네시스 대체, 입학연도별 세부 교양과 전공기초, 문서상 필수 제외·대체를 함께 계산합니다. 원 입력의 evaluationComplete=false는 변경하지 않고, 학생이 모든 명시 요건과 학점을 충족한 조회만 전체 충족을 표시합니다. 미충족 항목에 개인 이력 기반 면제를 임의 적용하지 않습니다. 메카24 교양40은 사용자 확정입니다. [실행 규칙과 호환성](../development/primary-graduation-policies.md#영어교양대체-판정-2026-12-01).

[복수·부전공/성적 등록 기준](../development/multi-major-and-ocr-alignment.md): 소융 선수과목의 기준은 학생 학번과 별개인 다중전공 합격 학기입니다. V36은 nullable 합격 시점만 추가하며 사용자 승인 후 로컬·운영 DB에 적용했습니다. 새 다중전공 진행률은 확인된 학과별 부분 결과를 보여주고 미확정 규칙·실제 전공 간 중복은 별도 확인으로 남깁니다. OCR 후보도 수동 입력과 동일한 학기별 개설 과목에서만 선택합니다.
