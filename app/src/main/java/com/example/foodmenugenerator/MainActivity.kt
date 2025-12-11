package com.example.foodmenugenerator

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

import android.widget.Toast
// ViewBindingによって生成されるクラスをインポート
import com.example.foodmenugenerator.databinding.ActivityMainBinding

// ★★★ 1. 必要なクラスのインポート ★★★
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.text.method.ScrollingMovementMethod // ★★★ この行を追加 ★★★
import android.content.Intent // ★★★ この行を追加 ★★★
/*class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }
}*/

class MainActivity : AppCompatActivity() {

    // ViewBindingのインスタンスを宣言
    private lateinit var binding: ActivityMainBinding

    // ★★★ 2. Gemini Model の初期化 ★★★
    // BuildConfig は、GradleでAPIキーを読み込んだ際に自動生成されます
    private lateinit var generativeModel: GenerativeModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ViewBindingを初期化し、レイアウトを設定
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ★★★ この行を追加して、TextViewのスクロールを有効にする ★★★
        binding.textViewMenuResult.movementMethod = ScrollingMovementMethod()

        // APIキーを使ってGenerativeModelを初期化
        // gemini-2.5-flash は高速で汎用的なモデルです。
        generativeModel = GenerativeModel(
            modelName = "gemini-2.5-flash",
            apiKey = BuildConfig.GEMINI_API_KEY // 安全に読み込んだキーを使用
        )

        // 献立提案ボタンのクリックリスナーを設定
        binding.buttonGetMenu.setOnClickListener {
            // ★★★ 献立テーマの入力値も取得 ★★★
            val menuTheme = binding.editTextMenuTheme.text.toString().trim()
            val personCountText = binding.editTextPersonCount.text.toString()

            if (personCountText.isNotEmpty()) {
                // 文字列を整数に変換
                val personCount = personCountText.toInt()

                // --- 【次のステップの作業領域】 ---
                // ★★★ 3. 献立取得関数を呼び出す ★★★
                // ★★★ 献立取得関数にテーマも渡すように修正 ★★★
                getMenuSuggestion(personCount, menuTheme)

            //    // デバッグ用: 入力された人数をトーストで表示
            //    Toast.makeText(
            //        this,
            //        "入力された人数: ${personCount}人。Gemini APIを呼び出します。",
            //        Toast.LENGTH_LONG
            //    ).show()

            } else {
                // 入力がない場合の警告表示
                Toast.makeText(this, "人数を入力してください", Toast.LENGTH_SHORT).show()
            }
        }
        // ★★★ NEW: 共有ボタンのクリックリスナーを追加 ★★★
        binding.buttonShareMenu.setOnClickListener {
            shareMenuResult()
        }
    }
    // ★★★ 献立取得関数の定義を修正 ★★★
    private fun getMenuSuggestion(personCount: Int, menuTheme: String) {

        // UIを更新し、処理中であることをユーザーに伝える
        binding.textViewMenuResult.text = "献立を提案中..."
        binding.buttonGetMenu.isEnabled = false // ボタンを無効化
        binding.buttonShareMenu.isEnabled = false // ★★★ 処理中は共有ボタンも無効化 ★★★

        // ★★★ プロンプト生成ロジックを条件分岐で修正 ★★★
        val prompt = if (menuTheme.isNotEmpty()) {
            // 献立テーマが入力されている場合
            "${personCount}人分の、テーマが「${menuTheme}」である今日の夕食の献立を、主菜、副菜、汁物に分けて提案してください。さらに、すべての献立に必要な食材と調味料のリスト（${personCount}人分の分量、単位付き）をそれぞれの献立ごとにリスト化してください。"
        } else {
            // 献立テーマが入力されていない場合 (従来通り)
            "${personCount}人分の、今日の夕食の献立を、主菜、副菜、汁物に分けて提案してください。さらに、すべての献立に必要な食材と調味料のリスト（${personCount}人分の分量、単位付き）をそれぞれの献立ごとにリスト化してください。"
        }

        // 非同期でAPI呼び出しを行うためのコルーチンを起動 (IOスレッドを使用)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // API呼び出し
                val response = generativeModel.generateContent(prompt)

                // UIの更新はメインスレッドで行う必要がある
                withContext(Dispatchers.Main) {
                    val resultText = response.text ?: "献立の取得に失敗しました。"
                    binding.textViewMenuResult.text = resultText
                    binding.buttonGetMenu.isEnabled = true

                    // ★★★ 献立が取得できたら共有ボタンを有効化 ★★★
                    if (resultText.isNotEmpty() && resultText != "献立の取得に失敗しました。") {
                        binding.buttonShareMenu.isEnabled = true
                    }
                }


            } catch (e: Exception) {
                // エラーが発生した場合
                withContext(Dispatchers.Main) {
                    binding.textViewMenuResult.text = "エラーが発生しました: ${e.message}"
                    binding.buttonGetMenu.isEnabled = true
                    binding.buttonShareMenu.isEnabled = false // エラー時は無効のまま
                    e.printStackTrace()

                }
            }
        }
    }

    // ★★★ NEW: 共有ロジック関数 ★★★
    private fun shareMenuResult() {
        val resultText = binding.textViewMenuResult.text.toString()

        if (resultText.isNotEmpty() && resultText != "献立を提案中..." && resultText != "ここに献立メニューが表示されます") {
            // 共有インテントを作成
            val sendIntent: Intent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_TEXT, resultText) // 送信するテキストを設定
                type = "text/plain" // テキストデータであることを指定
            }

            // 共有ダイアログを起動
            val shareIntent = Intent.createChooser(sendIntent, "献立メニューを共有")
            startActivity(shareIntent)

        } else {
            Toast.makeText(this, "共有する献立メニューがありません", Toast.LENGTH_SHORT).show()
        }
    }
}