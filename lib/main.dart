import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'cubit/detox_cubit.dart';
import 'screens/home_screen.dart';
import 'theme/night_guard_theme.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  SystemChrome.setSystemUIOverlayStyle(
    const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      statusBarIconBrightness: Brightness.light,
      systemNavigationBarColor: NightGuardColors.canvas,
      systemNavigationBarIconBrightness: Brightness.light,
    ),
  );

  runApp(
    BlocProvider(
      create: (context) => DetoxCubit(),
      child: const MainApp(),
    ),
  );
}

class MainApp extends StatefulWidget {
  const MainApp({super.key});

  @override
  State<MainApp> createState() => _MainAppState();
}

class _MainAppState extends State<MainApp> with WidgetsBindingObserver {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      // Refresh native state when returning to the app
      // (e.g. after granting permissions in Android Settings)
      context.read<DetoxCubit>().refresh();
    }
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Night Guard',
      debugShowCheckedModeBanner: false,
      theme: NightGuardTheme.darkTheme,
      home: const HomeScreen(),
    );
  }
}
