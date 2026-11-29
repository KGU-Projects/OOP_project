package game.ui.components;

/**
 * 스테이지 번호별 공통 배경 이미지(resources 기준 경로). 맵 화면과 퀴즈 화면이 같은 번호로 같은 파일을 쓴다.
 * STAGE 1 남색, 2 갈색, 3 녹색, 4 보라색 벽돌. 번호가 범위 밖이면 null(기존 배경 유지).
 */
public final class StageBackgrounds {

    public static final int FIRST_STAGE = 1;
    public static final int LAST_STAGE = 4;

    private StageBackgrounds() {
    }

    /** 스테이지 번호에 맞는 배경 파일 경로. 지원하지 않는 번호면 null. */
    public static String fileFor(int stageNumber) {
        if (stageNumber < FIRST_STAGE || stageNumber > LAST_STAGE) {
            return null;
        }
        return "stage/stage_" + stageNumber + "_background.png";
    }
}
