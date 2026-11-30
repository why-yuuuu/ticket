ALTER TABLE movie
    ADD COLUMN genre VARCHAR(80) NULL AFTER original_title,
    ADD COLUMN director VARCHAR(120) NULL AFTER genre,
    ADD COLUMN cast_members VARCHAR(255) NULL AFTER director;

UPDATE movie SET genre = CASE title
    WHEN '沙丘：第二部' THEN '科幻,冒险'
    WHEN '奥本海默' THEN '剧情,传记'
    WHEN '蜘蛛侠：纵横宇宙' THEN '动画,科幻'
    WHEN '流浪地球2' THEN '科幻,灾难'
    WHEN '周处除三害' THEN '犯罪,剧情'
    WHEN '沙丘' THEN '科幻,冒险'
    ELSE genre
END
WHERE genre IS NULL;

UPDATE movie SET director = CASE title
    WHEN '沙丘：第二部' THEN '丹尼斯·维伦纽瓦'
    WHEN '奥本海默' THEN '克里斯托弗·诺兰'
    WHEN '蜘蛛侠：纵横宇宙' THEN '华金·多斯·桑托斯'
    WHEN '流浪地球2' THEN '郭帆'
    WHEN '周处除三害' THEN '黄精甫'
    WHEN '沙丘' THEN '丹尼斯·维伦纽瓦'
    ELSE director
END
WHERE director IS NULL;
