import 'package:flutter/material.dart';

/// Compact rounded badge displaying a short status or duration label.
class StatusPill extends StatelessWidget {
  final String label;
  final Color color;
  final Color? textColor;
  final double letterSpacing;

  const StatusPill({
    super.key,
    required this.label,
    required this.color,
    this.textColor,
    this.letterSpacing = 0.6,
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.14),
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: color.withValues(alpha: 0.4)),
      ),
      child: Text(
        label,
        style: TextStyle(
          fontSize: 11.5,
          fontWeight: FontWeight.w700,
          letterSpacing: letterSpacing,
          color: textColor ?? color,
        ),
      ),
    );
  }
}
