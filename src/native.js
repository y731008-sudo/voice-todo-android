import { Capacitor } from '@capacitor/core';
import { App } from '@capacitor/app';
import { LocalNotifications } from '@capacitor/local-notifications';
import { SpeechRecognition } from '@capacitor-community/speech-recognition';
import { TextToSpeech } from '@capacitor-community/text-to-speech';
window.Native = { isNative: Capacitor.isNativePlatform(), App, LocalNotifications, SpeechRecognition, TextToSpeech };
