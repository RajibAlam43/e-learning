package com.gii.api.model.request.admin;

public enum ThumbnailOwnerType {
  COURSE("courses"),
  COLLECTION("collections"),
  MEDIA_ASSET("media-assets"),
  FACULTY("faculty"),
  ARTICLE("articles");

  private final String path;

  ThumbnailOwnerType(String path) {
    this.path = path;
  }

  public String path() {
    return path;
  }
}
