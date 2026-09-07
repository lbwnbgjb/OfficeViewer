package com.creeper.docviewer.common

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.viewbinding.ViewBinding

// BaseBindingFragment.kt
abstract class BaseBindingFragment<VB : ViewBinding>(
    private val inflate: (LayoutInflater, ViewGroup?, Boolean) -> VB
) : Fragment() {

    private var _binding: VB? = null
    protected val binding: VB
        get() = requireNotNull(_binding) {
            "binding 只在 onCreateView 之后、onDestroyView 之前可用，视图相关逻辑请放在 onViewCreated"
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflate(inflater, container, false).also { _binding = it }.root

    override fun onDestroyView() {
        _binding = null   // 必须置空，否则 Fragment 视图泄漏
        super.onDestroyView()
    }
}