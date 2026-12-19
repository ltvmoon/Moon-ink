package com.example.data

object BundledLibrary {

    const val BOOK_ID_MOON_INK = "bundled_moon_ink_manifesto"
    const val BOOK_ID_SILENT_STUDY = "bundled_silent_study"
    const val BOOK_ID_NIGHT_ASTROLABE = "bundled_night_astrolabe"

    fun seedEntities(): List<BookEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            BookEntity(
                id = BOOK_ID_MOON_INK,
                title = "Mực Trăng & Nghệ Thuật Đọc Chậm",
                author = "Trần Minh Quân",
                format = BookFormat.BUNDLED,
                sourcePath = BOOK_ID_MOON_INK,
                coverDrawableName = "img_cover_ink_mountain_1797695275327",
                currentPage = 0,
                totalPages = 12,
                currentChapterIndex = 0,
                progressFraction = 0f,
                lastReadAt = now - 3_600_000L,
                addedAt = now - 86_400_000L * 3,
                isBundled = true
            ),
            BookEntity(
                id = BOOK_ID_SILENT_STUDY,
                title = "Thư Phòng Tĩnh Lặng",
                author = "Nguyễn Thảo Vy",
                format = BookFormat.BUNDLED,
                sourcePath = BOOK_ID_SILENT_STUDY,
                coverDrawableName = "img_cover_lantern_scholar_1797695276106",
                currentPage = 0,
                totalPages = 10,
                currentChapterIndex = 0,
                progressFraction = 0f,
                lastReadAt = now - 7_200_000L,
                addedAt = now - 86_400_000L * 2,
                isBundled = true
            ),
            BookEntity(
                id = BOOK_ID_NIGHT_ASTROLABE,
                title = "La Bàn Giữa Trời Sao",
                author = "Marcus Aurelius & Hiệu Đính",
                format = BookFormat.BUNDLED,
                sourcePath = BOOK_ID_NIGHT_ASTROLABE,
                coverDrawableName = "img_cover_compass_stars_1797695275304",
                currentPage = 0,
                totalPages = 10,
                currentChapterIndex = 0,
                progressFraction = 0f,
                lastReadAt = 0L,
                addedAt = now - 86_400_000L,
                isBundled = true
            )
        )
    }

    const val PAYPAL_SUPPORT_LINK_ID = "link_paypal"
    const val LEGACY_COFFEE_LINK_ID = "link_coffee"
    const val PAYPAL_DONATE_EMAIL = "ltvmoon@gmail.com"
    const val PAYPAL_DONATE_URL =
        "https://www.paypal.com/donate/?business=ltvmoon%40gmail.com&no_recurring=0&currency_code=USD"

    const val BANK_NAME = "VIB"
    const val BANK_ACCOUNT_HOLDER = "LƯƠNG THIÊN TÀI NGHĨA"
    const val BANK_ACCOUNT_NUMBER = "353326404"

    fun paypalSupportLink(createdAt: Long = System.currentTimeMillis()): SupportLinkEntity {
        return SupportLinkEntity(
            id = PAYPAL_SUPPORT_LINK_ID,
            label = "Donate via PayPal",
            url = PAYPAL_DONATE_URL,
            platform = PAYPAL_DONATE_EMAIL,
            createdAt = createdAt
        )
    }

    fun defaultSupportLinks(): List<SupportLinkEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            paypalSupportLink(createdAt = now),
            SupportLinkEntity(
                id = "link_shopee",
                label = "Phụ kiện đọc sách",
                url = "https://shopee.vn",
                platform = "Shopee",
                createdAt = now + 1
            )
        )
    }

    fun defaultCategories(): List<CategoryEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            CategoryEntity(id = "cat_favorite", name = "Yêu thích", iconId = "heart", createdAt = now),
            CategoryEntity(id = "cat_study", name = "Thư phòng", iconId = "house", createdAt = now + 1),
            CategoryEntity(id = "cat_philosophy", name = "Triết học", iconId = "moon", createdAt = now + 2),
            CategoryEntity(id = "cat_cozy", name = "Đọc chậm", iconId = "bow", createdAt = now + 3)
        )
    }

    fun defaultBookCategoryRefs(): List<BookCategoryCrossRef> = listOf(
        BookCategoryCrossRef(BOOK_ID_MOON_INK, "cat_favorite"),
        BookCategoryCrossRef(BOOK_ID_MOON_INK, "cat_cozy"),
        BookCategoryCrossRef(BOOK_ID_SILENT_STUDY, "cat_study"),
        BookCategoryCrossRef(BOOK_ID_SILENT_STUDY, "cat_cozy"),
        BookCategoryCrossRef(BOOK_ID_NIGHT_ASTROLABE, "cat_philosophy")
    )

    fun loadContent(bookId: String): ParsedBookContent? = when (bookId) {
        BOOK_ID_MOON_INK -> ParsedBookContent(
            title = "Mực Trăng & Nghệ Thuật Đọc Chậm",
            author = "Trần Minh Quân",
            chapters = listOf(
                BookChapter(
                    index = 0,
                    title = "Chương I — Mặt Giấy Không Chói",
                    blocks = listOf(
                        ReaderBlock.Heading("Chương I — Mặt Giấy Không Chói"),
                        ReaderBlock.Paragraph("Khi đôi mắt đã mệt mỏi vì hàng nghìn thông báo phát sáng suốt cả ngày dài, điều chúng tìm kiếm không phải là thêm một nguồn sáng nữa, mà là sự tĩnh tại của mực trên giấy. Công nghệ mực điện tử nhắc nhở ta rằng đọc sách là một nghi thức chậm rãi, nơi từng dòng chữ nằm yên như đá khắc trên bia cổ."),
                        ReaderBlock.Quote("“Ánh sáng dịu nhất là ánh sáng phản chiếu lại từ thế giới xung quanh, chứ không phải chiếu thẳng vào đáy mắt.”"),
                        ReaderBlock.Paragraph("Trên trang giấy E-Ink, mỗi lần lật trang đều có nhịp điệu riêng. Không có thanh cuộn vô tận thôi thúc ta lướt nhanh, chỉ còn lại những khối văn bản vuông vức và khoảng trắng đủ rộng để tâm trí dừng lại suy ngẫm. Khoảng lặng ấy cho phép ký ức gắn kết câu trước với câu sau một cách bền vững."),
                        ReaderBlock.Paragraph("Hãy thử đọc ba trang đầu tiên với nhịp thở đều. Cảm nhận khoảng cách giữa các dòng chữ, độ dày nhẹ của nét chữ serif và lớp vân giấy mịn được khóa tĩnh theo tọa độ màn hình. Mọi chi tiết quang học đều được tiết chế để không có gì chen ngang cuộc đối thoại giữa bạn và tác giả."),
                        ReaderBlock.Divider,
                        ReaderBlock.Paragraph("Nếu bạn đọc vào buổi tối, hãy giảm dần độ sáng hoặc bật cảm biến ánh sáng môi trường. Một chút bộ lọc ấm giúp giữ lại sắc giấy ngà dịu mắt, đồng thời tôn trọng nhịp sinh học tự nhiên trước khi ngủ.")
                    )
                ),
                BookChapter(
                    index = 1,
                    title = "Chương II — Kỷ Luật Của 30 Phút",
                    blocks = listOf(
                        ReaderBlock.Heading("Chương II — Kỷ Luật Của 30 Phút"),
                        ReaderBlock.Paragraph("Không cần phải dành trọn cuối tuần mới có thể đọc hết một cuốn sách dày. Chỉ ba mươi phút tập trung mỗi ngày — tương đương thời gian lướt tin tức ngẫu nhiên — đủ để bạn đi qua hai mươi đến hai mươi lăm cuốn sách mỗi năm."),
                        ReaderBlock.Paragraph("Quy tắc nghỉ mắt 20-20-20 cũng là một người bạn đồng hành lặng lẽ: sau hai mươi phút đọc liên tục, hãy hướng mắt ra xa khoảng sáu mét trong hai mươi giây. Thói quen nhỏ ấy giữ cho cơ điều tiết mắt luôn mềm mại, kể cả khi bạn say mê theo dõi một chương hồi kịch tính."),
                        ReaderBlock.Quote("“Một hạt giống tư tưởng không nảy mầm nhờ trận mưa xối xả một giờ, mà nhờ làn sương đều đặn mỗi sớm mai.”"),
                        ReaderBlock.Paragraph("Mỗi lần bạn đọc trọn ba mươi phút trong ngày, người bạn Linh Thú trong góc thống kê sẽ ghi nhận công sức ấy. Nó không hối thúc bằng âm thanh ồn ào hay huy hiệu sặc sỡ; nó chỉ lớn lên âm thầm theo từng nét mực bạn tích lũy.")
                    )
                ),
                BookChapter(
                    index = 2,
                    title = "Chương III — Khoảng Trắng Giữa Hai Câu",
                    blocks = listOf(
                        ReaderBlock.Heading("Chương III — Khoảng Trắng Giữa Hai Câu"),
                        ReaderBlock.Paragraph("Nghệ thuật trình bày sách từ thế kỷ thứ mười lăm đã hiểu rằng lề giấy rộng không phải sự lãng phí. Đó là nơi bàn tay nghỉ ngơi mà không che khuất chữ, là nơi người đọc viết những ghi chú nhỏ, và là khung thở giúp đôi mắt định vị nhanh chóng khi chuyển dòng."),
                        ReaderBlock.Paragraph("Trong thư viện nhỏ của Moon-Ink, bạn có thể nhập tệp EPUB, PDF hoặc TXT trực tiếp từ bộ nhớ máy thông qua bộ chọn tài liệu an toàn của hệ thống. Với tệp PDF nhiều lề trắng, tính năng cắt lề tự động sẽ mở rộng vùng chữ thêm hai mươi đến ba mươi phần trăm mà không làm méo bố cục gốc."),
                        ReaderBlock.Paragraph("Chúc bạn có những giờ đọc sâu, thanh thản và bền bỉ.")
                    )
                )
            )
        )

        BOOK_ID_SILENT_STUDY -> ParsedBookContent(
            title = "Thư Phòng Tĩnh Lặng",
            author = "Nguyễn Thảo Vy",
            chapters = listOf(
                BookChapter(
                    index = 0,
                    title = "Phần I — Ánh Đèn Đá Bên Kệ Sách",
                    blocks = listOf(
                        ReaderBlock.Heading("Phần I — Ánh Đèn Đá Bên Kệ Sách"),
                        ReaderBlock.Paragraph("Trong một góc thư phòng cũ cuối con hẻm nhỏ, ngọn đèn đá luôn được thắp lên đúng bảy giờ tối. Mùi giấy khô hòa quyện với hương trà xanh tạo nên một ranh giới vô hình tách biệt hẳn với tiếng xe cộ ngoài kia."),
                        ReaderBlock.Paragraph("Mỗi cuốn sách trên giá đều mang một dấu vân tay của thời gian: quyển có mép giấy sờn vì được đọc đi đọc lại vào mùa mưa, quyển kẹp chiếc lá phong khô giữa trang tám mươi hai như một lời hẹn chưa nói."),
                        ReaderBlock.Quote("“Người giữ sách không sở hữu tri thức; họ chỉ là người gác đền giữ cho ngọn đèn không tắt qua những đêm gió lớn.”"),
                        ReaderBlock.Paragraph("Khi sắp xếp thư mục trên kệ sách số, ta cũng đang dựng lại căn phòng ấy theo cách riêng. Văn học, triết học, ghi chép khoa học hay những trang thơ cũ — mỗi thư mục là một ngăn kéo gỗ gọn gàng để bạn tìm thấy ngay cuốn sách hợp với tâm trạng tối nay.")
                    )
                ),
                BookChapter(
                    index = 1,
                    title = "Phần II — Lắng Nghe Trang Sách",
                    blocks = listOf(
                        ReaderBlock.Heading("Phần II — Lắng Nghe Trang Sách"),
                        ReaderBlock.Paragraph("Có những buổi chiều đi bộ hoặc nhắm mắt nghỉ ngơi, đôi mắt muốn khép lại nhưng tâm trí vẫn muốn tiếp tục hành trình. Chế độ đọc thành tiếng (TTS) sẽ nhận diện ngôn ngữ tiếng Việt hay tiếng Anh trong từng đoạn để chuyển hóa mặt chữ thành lời kể chậm rãi."),
                        ReaderBlock.Paragraph("Giữa việc đọc bằng mắt và nghe bằng tai không hề có sự đối lập. Cả hai đều đưa ta trở về với truyền thống kể chuyện cổ xưa nhất của nhân loại: ngồi quanh ánh lửa nhỏ và lắng nghe những câu chuyện giúp ta hiểu rõ hơn về chính mình.")
                    )
                )
            )
        )

        BOOK_ID_NIGHT_ASTROLABE -> ParsedBookContent(
            title = "La Bàn Giữa Trời Sao",
            author = "Marcus Aurelius & Hiệu Đính",
            chapters = listOf(
                BookChapter(
                    index = 0,
                    title = "Meditations — On Stillness",
                    blocks = listOf(
                        ReaderBlock.Heading("Meditations — On Stillness"),
                        ReaderBlock.Paragraph("You have power over your mind, not outside events. Realize this, and you will find strength. Nowhere can a person find a quieter or more untroubled retreat than in their own soul."),
                        ReaderBlock.Quote("“The happiness of your life depends upon the quality of your thoughts.”"),
                        ReaderBlock.Paragraph("When you arise in the morning, think of what a precious privilege it is to be alive — to breathe, to think, to enjoy, to love. Spend less time arguing about what a good person should be, and quietly become one."),
                        ReaderBlock.Paragraph("A calm page under soft ambient light mirrors a calm mind. Notice how quickly noise fades when you give your full attention to a single paragraph at a time.")
                    )
                ),
                BookChapter(
                    index = 1,
                    title = "Suy Tưởng — Về Sự Bền Bỉ",
                    blocks = listOf(
                        ReaderBlock.Heading("Suy Tưởng — Về Sự Bền Bỉ"),
                        ReaderBlock.Paragraph("Chướng ngại trên đường không nằm ngoài con đường; chính cách ta đi qua nó làm nên con đường mới. Đừng vội vàng tìm kiếm đích đến khi chưa kịp nhìn kỹ bước chân ngay dưới mình."),
                        ReaderBlock.Paragraph("Những dòng ghi chép ngắn của bậc tiền nhân vốn không được viết để trưng bày trên giá cao. Chúng là chiếc la bàn bỏ túi, giúp người lữ hành tìm lại phương bắc mỗi khi bầu trời phủ đầy mây.")
                    )
                )
            )
        )

        else -> null
    }
}
