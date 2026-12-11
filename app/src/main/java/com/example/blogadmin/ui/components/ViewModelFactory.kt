package com.example.blogadmin.ui.components

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/**
 * 创建 ViewModel 并注入依赖。不依赖 Hilt：
 * 依赖都来自 AppContainer，这里用一个简单的工厂传进去。
 */
@Composable
inline fun <reified VM : ViewModel> appViewModel(
    key: String? = null,
    noinline create: () -> VM,
): VM = viewModel(key = key, factory = viewModelFactory { initializer { create() } })
