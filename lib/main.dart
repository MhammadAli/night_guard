import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'app.dart';
import 'core/theme/night_guard_colors.dart';
import 'data/datasources/detox_platform_datasource.dart';
import 'data/datasources/screen_guard_platform_datasource.dart';
import 'data/repositories/detox_repository_impl.dart';
import 'domain/usecases/cancel_detox_schedule.dart';
import 'domain/usecases/get_detox_status.dart';
import 'domain/usecases/request_detox_permission.dart';
import 'domain/usecases/save_detox_schedule.dart';
import 'domain/usecases/toggle_content_category.dart';
import 'domain/usecases/watch_detox_events.dart';
import 'presentation/cubit/detox_cubit.dart';
import 'presentation/cubit/screen_guard_cubit.dart';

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

  const dataSource = MethodChannelDetoxDataSource();
  const repository = DetoxRepositoryImpl(dataSource);
  const screenGuardDataSource = MethodChannelScreenGuardDataSource();

  runApp(
    MultiBlocProvider(
      providers: [
        BlocProvider(
          create: (_) => DetoxCubit(
            getDetoxStatus: const GetDetoxStatus(repository),
            saveDetoxSchedule: const SaveDetoxSchedule(repository),
            cancelDetoxSchedule: const CancelDetoxSchedule(repository),
            requestDetoxPermission: const RequestDetoxPermission(repository),
            toggleContentCategory: const ToggleContentCategory(repository),
            watchDetoxEvents: const WatchDetoxEvents(repository),
            repository: repository,
          ),
        ),
        BlocProvider(
          create: (_) => ScreenGuardCubit(dataSource: screenGuardDataSource),
        ),
      ],
      child: const NightGuardApp(),
    ),
  );
}
