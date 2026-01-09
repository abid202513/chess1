package com.example.chess.dto;

public class MoveDto {
    private int fromX;
    private int fromY;
    private int toX;
    private int toY;
    private String san;

    public MoveDto() {}

    public MoveDto(int fx, int fy, int tx, int ty) { this.fromX = fx; this.fromY = fy; this.toX = tx; this.toY = ty; }

    public int getFromX() { return fromX; }
    public void setFromX(int fromX) { this.fromX = fromX; }
    public int getFromY() { return fromY; }
    public void setFromY(int fromY) { this.fromY = fromY; }
    public int getToX() { return toX; }
    public void setToX(int toX) { this.toX = toX; }
    public int getToY() { return toY; }
    public void setToY(int toY) { this.toY = toY; }
    public String getSan() { return san; }
    public void setSan(String san) { this.san = san; }
}
