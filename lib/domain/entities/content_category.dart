/// Blocklist content categories managed by the content filter.
enum ContentCategory {
  adult,
  drugs,
  gambling,
  dating;

  bool get isAlwaysEnabled => this == ContentCategory.adult;
}
